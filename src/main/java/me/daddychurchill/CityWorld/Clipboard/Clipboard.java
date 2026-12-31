package me.daddychurchill.CityWorld.Clipboard;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import me.daddychurchill.CityWorld.Clipboard.PasteProvider.SchematicFamily;
import me.daddychurchill.CityWorld.Support.SupportBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * One placeable classic building: a native {@link StructureTemplate} (converted once from a legacy
 * {@code .schematic}) plus the CityWorld placement metadata from its {@code .schematic.yml} sidecar.
 *
 * <p>This is the modern counterpart of upstream's {@code Clipboard} — same role (name, footprint,
 * odds, ground level, decayability, insets), but the block data lives in a {@code StructureTemplate}
 * so loading, placing and re-saving are native. Placement goes through {@link StructureTemplate}
 * rather than the per-chunk {@code RealBlocks}, which lets a multi-chunk building drop in one call.
 */
public final class Clipboard {

    public final String name;
    public final SchematicFamily family;
    private final StructureTemplate template;

    public final int sizeX;
    public final int sizeY;
    public final int sizeZ;
    /** Footprint in chunks (rounded up). */
    public final int chunkX;
    public final int chunkZ;

    // Metadata from the .yml sidecar (upstream defaults).
    public final int groundLevelY;
    public final boolean flipableX;
    public final boolean flipableZ;
    public final double oddsOfAppearance;
    public final boolean decayable;
    /** Per-schematic override for the world's {@code oddsOfPristineBuilding}; {@code < 0} = use the world's. */
    public final double pristineChance;
    public final boolean broadcastLocation;

    /**
     * {@code Title:} in the {@code .yml} — the building's display name, used when it announces itself.
     * Defaults to the file's own name, which is fine for a catalog already named "Fire Station" but not
     * for a bare {@code winchester.schematic}: a title lets that read "The Winchester Tavern".
     */
    public final String title;

    /**
     * {@code Biome:} in the {@code .yml} (7.3) — the biomes this build belongs to, as a {@code BiomeMatch} list:
     * exact ids, {@code #tags}, or words ({@code "Biome: desert, badlands"} is every biome of any mod with either
     * in its name). A build with one appears only where its site's centre stands in one of them; without, anywhere,
     * as always.
     */
    public final me.daddychurchill.CityWorld.worldgen.BiomeMatch biomes;

    /**
     * The worlds this build belongs to, from its .yml's {@code Look:} line (7.4): style names ({@code modern},
     * {@code apocalypse} ...) and looks ({@code world.look}). Empty: every world. How a mod's world type keeps its
     * buildings to itself.
     */
    public final java.util.List<String> looks;

    /** Whether this build may appear in this world, by its {@code Look:} line. */
    public boolean fitsWorld(me.daddychurchill.CityWorld.CityWorldGenerator generator) {
        String look = me.daddychurchill.CityWorld.Support.Palettes.lookOf(generator);
        // a pack's fit-out may leave this build out of its world (leave_out, 7.4)
        if (me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.leftOut(name, generator.worldStyle.name(), look))
            return false;
        if (looks.isEmpty())
            return true;
        for (String name : looks)
            if (name.equalsIgnoreCase(generator.worldStyle.name()) || name.equalsIgnoreCase(look))
                return true;
        return false;
    }

    /**
     * {@code Ocean: true} in the {@code .yml} — an offshore build (rig, ship, lighthouse) that sits
     * <em>on</em> deep open water at the surface, on its own legs/hull, with no foundation: it places
     * only in genuinely deep water and the mod does nothing to the terrain, just drops the build in.
     */
    public final boolean ocean;

    /**
     * {@code KeepAir: true} in the {@code .yml} — place the schematic's air blocks instead of skipping
     * them, so enclosed voids (a cellar, a hollow tower) stay open rather than being filled by the
     * terrain the build overlays. Costs the overlay behaviour (the whole bounding box, air included, is
     * stamped over the ground), so it is opt-in for builds that carry their own interior.
     */
    public final boolean keepAir;

    /**
     * {@code Anchor: true} in the {@code .yml}, only meaningful with {@link #ocean} — after placing,
     * extend each solid column of the build's bottom row straight down until it meets the sea floor, so
     * an offshore build stands on real legs to the seabed instead of floating on a stub of rock.
     */
    public final boolean anchor;
    /**
     * {@code Loot:} in the {@code .yml} — the loot table every container in this schematic that has none
     * of its own gets ({@code minecraft:chests/village/village_toolsmith}, say). Null when unset, in which
     * case {@code cityworld:chests/schematic/<name>} is used if a datapack ships it, else the lot's table.
     */
    public final String loot;

    /**
     * {@code NoLoot:} in the {@code .yml} — containers the end-of-lot loot pass leaves alone, by block id, each a
     * name or a pattern with {@code *} ({@code NoLoot: minecraft:*_shelf, minecraft:decorated_pot}); {@code NoLoot:
     * all} for every container in the build. For a container that is part of the look and not a store: a cross
     * built of shelves came out stocked (owner, 2026-11-27).
     */
    public final java.util.List<String> noLoot;

    /** Whether a container of this block is one the sidecar's {@code NoLoot:} names. */
    public boolean keepsEmpty(net.minecraft.world.level.block.state.BlockState state) {
        if (noLoot.isEmpty())
            return false;
        String id = String.valueOf(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        for (String pattern : noLoot) {
            if (pattern.equals("all") || pattern.equals("*") || pattern.equals(id))
                return true;
            String p = pattern.indexOf(':') < 0 ? "minecraft:" + pattern : pattern;
            if (p.equals(id))
                return true;
            int star = p.indexOf('*');
            if (star >= 0 && id.startsWith(p.substring(0, star)) && id.endsWith(p.substring(star + 1))
                    && id.length() >= p.length() - 1)
                return true;
        }
        return false;
    }

    /**
     * {@code Driveway:} sidecar lines — where the build's own ground (a car park, a forecourt, a drive) meets its
     * edge and a road there should drop its sidewalk and lamp posts to let vehicles in. Each entry is {@code
     * {side, from, to}} in the schematic's OWN frame before any rotation or mirroring: side 0 north, 1 south, 2
     * east, 3 west; {@code from}..{@code to} the inclusive block offsets along that edge counted from its west end
     * (north/south sides) or north end (east/west), or -1 for the whole edge. {@code "Driveway: south 16-22"},
     * {@code "Driveway: east"}, several on one line with commas or on more lines.
     */
    public final java.util.List<int[]> driveways;

    /**
     * {@code Interior:} sidecar line (8.2): what the inside of a build that is an empty shell is furnished as, by storey
     * from the ground, the last name for every storey over it ({@code Interior: temple}, {@code Interior: shop, flats}).
     * The names are those a building kind's floors take, {@code temple}, {@code hotel_rooms}, or a pack's own with room
     * files for it. Empty: the build is left as it is. {@link SchematicInterior} draws it.
     */
    public final java.util.List<String> interior;

    private Clipboard(String name, SchematicFamily family, StructureTemplate template, Meta meta) {
        this.name = name;
        this.family = family;
        this.template = template;
        this.sizeX = template.getSize().getX();
        this.sizeY = template.getSize().getY();
        this.sizeZ = template.getSize().getZ();
        this.chunkX = ceilDiv(sizeX, SupportBlocks.sectionBlockWidth);
        this.chunkZ = ceilDiv(sizeZ, SupportBlocks.sectionBlockWidth);
        this.groundLevelY = meta.groundLevelY;
        this.flipableX = meta.flipableX;
        this.flipableZ = meta.flipableZ;
        this.oddsOfAppearance = meta.oddsOfAppearance;
        this.biomes = meta.biomes;
        this.looks = java.util.List.copyOf(meta.looks);
        this.decayable = meta.decayable;
        this.pristineChance = meta.pristineChance;
        this.broadcastLocation = meta.broadcastLocation;
        this.title = meta.title == null || meta.title.isBlank() ? name : meta.title;
        this.ocean = meta.ocean;
        this.keepAir = meta.keepAir;
        this.anchor = meta.anchor;
        this.loot = meta.loot == null || meta.loot.isBlank() ? null : meta.loot.trim();
        this.noLoot = java.util.List.copyOf(meta.noLoot);
        this.driveways = java.util.List.copyOf(meta.driveways);
        this.interior = java.util.List.copyOf(meta.interior);
        for (String use : interior)
            if (!SchematicInterior.known(use))
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.warn("Schematic {}: nothing furnishes an interior as \"{}\"", name, use);
    }

    private volatile Templates.Cells cells;

    /** What the build is made of, cell by cell, unturned. */
    Templates.Cells cells() {
        Templates.Cells c = cells;
        if (c == null)
            cells = c = Templates.cells(template);
        return c;
    }

    /** The interior last planned for this build: its chunks are drawn one after another, and read the same plan. */
    volatile SchematicInterior interiorPlan;

    /**
     * The driveway cells on the build's edge once it is placed turned and mirrored: each {@code {x, z}} relative
     * to the placed build's NW corner, in {@code 0..rotSizeX-1} by {@code 0..rotSizeZ-1}. Vanilla's own
     * {@link StructureTemplate#transform} does the turning, so the cells land exactly where the paste puts them.
     */
    public java.util.List<int[]> drivewayCells(Rotation rotation, Mirror mirror) {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        if (driveways.isEmpty())
            return out;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        for (int[] c : new int[][] { { 0, 0 }, { sizeX - 1, 0 }, { 0, sizeZ - 1 }, { sizeX - 1, sizeZ - 1 } }) {
            BlockPos t = StructureTemplate.transform(new BlockPos(c[0], 0, c[1]), mirror, rotation, BlockPos.ZERO);
            minX = Math.min(minX, t.getX());
            minZ = Math.min(minZ, t.getZ());
        }
        for (int[] c : unturnedDrivewayCells()) {
            BlockPos t = StructureTemplate.transform(new BlockPos(c[0], 0, c[1]), mirror, rotation, BlockPos.ZERO);
            out.add(new int[] { t.getX() - minX, t.getZ() - minZ });
        }
        return out;
    }

    /** The driveway cells as stored, {@code {x, z}} in the build's own orientation. */
    private java.util.List<int[]> unturnedDrivewayCells() {
        java.util.List<int[]> out = new java.util.ArrayList<>();
        for (int[] d : driveways) {
            boolean alongX = d[0] == 0 || d[0] == 1;
            int len = alongX ? sizeX : sizeZ;
            int from = d[1] < 0 ? 0 : Math.max(0, d[1]), to = d[2] < 0 ? len - 1 : Math.min(len - 1, d[2]);
            for (int i = from; i <= to; i++) {
                int sx = alongX ? i : d[0] == 2 ? sizeX - 1 : 0;
                int sz = alongX ? (d[0] == 0 ? 0 : sizeZ - 1) : i;
                out.add(new int[] { sx, sz });
            }
        }
        return out;
    }

    private volatile java.util.BitSet solid;

    /** Whether the build holds a block (not air) at a cell of its own, unturned, box; false outside it. */
    public boolean isSolid(int x, int y, int z) {
        if (x < 0 || x >= sizeX || y < 0 || y >= sizeY || z < 0 || z >= sizeZ)
            return false;
        java.util.BitSet s = solid;
        if (s == null)
            solid = s = Templates.solidCells(template);
        return s.get((y * sizeZ + z) * sizeX + x);
    }

    /**
     * Whether the build's driveway stands on layer {@code layer}: most of its driveway cells hold a block there
     * (a forecourt floor), rather than air (the drive is on the layer below). What decides whether the kerb in
     * front of it is dropped to the road or ramped up to the pavement.
     */
    public boolean drivewayOnLayer(int layer) {
        int cells = 0, solidCells = 0;
        for (int[] c : unturnedDrivewayCells()) {
            cells++;
            if (isSolid(c[0], layer, c[1]))
                solidCells++;
        }
        return cells > 0 && solidCells * 2 > cells;
    }

    private static int ceilDiv(int a, int b) {
        return (a + b - 1) / b;
    }

    /**
     * Load a clipboard from its legacy {@code .schematic} stream and an optional {@code .yml}
     * metadata stream. The block registry is the static {@link BuiltInRegistries#BLOCK} so this needs
     * no live level (a {@code StructureTemplate} is level-independent until placed).
     */
    public static Clipboard load(String name, SchematicFamily family, String fileName, InputStream data,
            InputStream yml) throws IOException {
        HolderGetter<Block> blocks = BuiltInRegistries.BLOCK;
        // Parse the .yml first: keepAir decides whether the reader drops the schematic's air blocks.
        Meta meta = yml != null ? Meta.parse(yml) : new Meta();
        StandIns.READING.set(name);
        StructureTemplate template;
        try {
            template = readTemplate(fileName, data, blocks, meta.keepAir);
        } finally {
            StandIns.READING.remove();
        }
        return new Clipboard(name, family, template, meta);
    }

    /** Pick a reader by file extension: native {@code .nbt}, WorldEdit {@code .schem}, or legacy. */
    private static StructureTemplate readTemplate(String fileName, InputStream data, HolderGetter<Block> blocks,
            boolean keepAir) throws IOException {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".nbt")) {
            // A .nbt file already IS a structure tag; data-fix it (old files) then load. Air handling
            // matches the other formats: recorded air is stripped unless KeepAir — a structure-block
            // export records explicit air for its whole box, which would stamp an air cuboid on terrain.
            CompoundTag tag = NbtIo.readCompressed(data, NbtAccounter.unlimitedHeap());
            return Templates.build(tag, tag.getInt("DataVersion").orElse(0), blocks, keepAir);
        }
        if (lower.endsWith(".schem"))
            return SpongeSchematic.read(data).toTemplate(blocks, keepAir);
        if (lower.endsWith(".litematic"))
            return LitematicSchematic.read(data).toTemplate(blocks, keepAir);
        return LegacySchematic.read(data).toTemplate(blocks, keepAir); // legacy .schematic
    }

    /**
     * Paste the building so its {@code groundLevelY} layer sits at {@code groundY}, with the NW
     * corner at {@code x, z}. One native placement call — handles a multi-chunk footprint itself.
     */
    public void paste(ServerLevelAccessor level, int x, int groundY, int z, RandomSource random) {
        paste(level, x, groundY, z, Rotation.NONE, Mirror.NONE, random);
    }

    /**
     * Paste the whole building turned by {@code rotation} and {@code mirror}, with the <em>turned</em>
     * footprint's NW corner at {@code (nwX, nwZ)} and its {@code groundLevelY} layer at {@code groundY}.
     * The same origin arithmetic as {@link #pasteChunk}, without the chunk clip, so a caller outside
     * worldgen (a command, a placement preview being committed) places the building in one call.
     * {@link #footprintChunkX}/{@link #footprintChunkZ} give the turned footprint's size.
     *
     * <p>Public API for other mods (StoryTeller's structure placement). Added after 5.7.1: a caller that
     * must also run against older CityWorld jars should look the method up and catch
     * {@code LinkageError}.
     */
    public void paste(ServerLevelAccessor level, int nwX, int groundY, int nwZ, Rotation rotation, Mirror mirror,
            RandomSource random) {
        BlockPos origin = template.getZeroPositionWithTransform(new BlockPos(nwX, groundY - groundLevelY, nwZ),
                mirror, rotation);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(mirror)
                .setIgnoreEntities(true)
                .addProcessor(substitutes(level))
                .addProcessor(fitOut(level, nwX, nwZ));
        template.placeInWorld(level, origin, origin, settings, random, Block.UPDATE_CLIENTS);
    }

    /**
     * The building's blocks as vanilla's structure NBT — {@code size}, {@code palette}, {@code blocks}
     * (positions and block entities) — in its unturned orientation, the same form a structure file
     * holds. A fresh copy on every call, so a caller can serialise or send it (a client-side placement
     * preview) without being able to change the library's copy.
     *
     * <p>Public API for other mods; added after 5.7.1, see {@link #paste(ServerLevelAccessor, int, int, int,
     * Rotation, Mirror, RandomSource)} for how to call it safely against older jars.
     */
    public CompoundTag saveTemplate() {
        return template.save(new CompoundTag());
    }

    /**
     * Paste only the part of this building that falls inside one chunk. Same origin arithmetic as
     * {@link #paste} — the whole building's NW corner is {@code (nwX, nwZ)} and its {@code groundLevelY}
     * layer sits at {@code groundY} — but a placement bounding box clipped to the chunk means the call
     * writes nothing outside it. That is what lets a multi-chunk building be placed one chunk at a time
     * during worldgen decoration, where the region only permits writes to the chunk being decorated
     * (a whole-footprint {@link #paste} would try to write neighbours and be rejected/dropped).
     *
     * <p>Blocks are the same regardless of which chunk triggers a given world position, so the seams
     * line up across chunk boundaries.
     *
     * <p>{@code rotation}/{@code mirror} turn the whole building about its footprint. {@code (nwX, nwZ)}
     * is still the NW corner the <em>rotated</em> footprint should occupy — {@link #footprintChunkX}/
     * {@link #footprintChunkZ} give that footprint's size in chunks (swapped for 90°/270°). The origin
     * arithmetic is vanilla's own {@code getZeroPositionWithTransform}, which returns the placement
     * offset that lands the transformed structure's minimum corner exactly on the target (pivot stays
     * at {@code ZERO}) — the same pairing {@code FossilFeature} uses. The clip bounding box is world
     * space, so it needs no rotation awareness; it just restricts writes to this chunk.
     */
    public void pasteChunk(ServerLevelAccessor level, int nwX, int groundY, int nwZ,
            int chunkMinX, int chunkMinZ, Rotation rotation, Mirror mirror, RandomSource random) {
        int bottom = groundY - groundLevelY;
        BlockPos origin = template.getZeroPositionWithTransform(new BlockPos(nwX, bottom, nwZ), mirror, rotation);
        BoundingBox chunkBox = new BoundingBox(chunkMinX, bottom, chunkMinZ,
                chunkMinX + 15, bottom + sizeY, chunkMinZ + 15);
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(rotation)
                .setMirror(mirror)
                .setIgnoreEntities(true)
                .setBoundingBox(chunkBox)
                .addProcessor(substitutes(level))
                .addProcessor(fitOut(level, nwX, nwZ));
        template.placeInWorld(level, origin, origin, settings, random, Block.UPDATE_CLIENTS);
    }

    /**
     * A schematic's blocks through the pack's block substitutes ({@code CityWorldDataMaps.SUBSTITUTE}) and, in a world
     * with its working lights off, {@code CityWorldDataMaps.UNLIT}, as every
     * block CityWorld draws itself goes: vanilla's template placement writes straight to the level, so without this
     * a schematic building kept its wool and iron under the neutral palette (measured 2026-10-04). Block entities
     * are kept only where the block is unchanged.
     */
    private static net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor substitutes(
            ServerLevelAccessor level) {
        var dimension = level.getLevel().dimension();
        me.daddychurchill.CityWorld.compat.Environment realm = dimension == net.minecraft.world.level.Level.NETHER
                ? me.daddychurchill.CityWorld.compat.Environment.NETHER
                : dimension == net.minecraft.world.level.Level.END ? me.daddychurchill.CityWorld.compat.Environment.THE_END
                        : me.daddychurchill.CityWorld.compat.Environment.NORMAL;
        boolean lightsOn = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.lightsOn(level);
        // 26.2: StructureProcessor is an interface, with process(...) and a codec in place of getType()
        String look = me.daddychurchill.CityWorld.Support.MaterialTags.currentLook();
        return new net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor() {
            // A look's "joined" swaps (worldgen/LookSwaps): a schematic's fences come unjoined (the game joins them
            // after they are placed), so whether one stands in a run is read from the schematic: a fence, gate,
            // wall or pane with another beside it. Such blocks wait for the whole paste to be known.
            private final java.util.Set<BlockPos> family = new java.util.HashSet<>(), waiting = new java.util.HashSet<>();

            @Override
            public net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo process(
                    net.minecraft.world.level.LevelReader reader, BlockPos target, BlockPos reference,
                    net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo raw,
                    net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo info,
                    StructurePlaceSettings settings,
                    net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate template) {
                var block = info.state().getBlock();
                if (block instanceof net.minecraft.world.level.block.FenceBlock
                        || block instanceof net.minecraft.world.level.block.FenceGateBlock
                        || block instanceof net.minecraft.world.level.block.WallBlock
                        || block instanceof net.minecraft.world.level.block.IronBarsBlock)
                    family.add(info.pos().immutable());
                if (me.daddychurchill.CityWorld.worldgen.LookSwaps.joinedFor(look, block) != null) {
                    waiting.add(info.pos().immutable());
                    return info;
                }
                var swapped = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.substitute(info.state(), info.pos(), realm, lightsOn);
                if (swapped == info.state())
                    return info;
                return new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        info.pos(), swapped, swapped.getBlock() == info.state().getBlock() ? info.nbt() : null);
            }

            @Override
            public java.util.List<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo> finalizeProcessing(
                    ServerLevelAccessor world, BlockPos offset, BlockPos pos,
                    java.util.List<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo> originals,
                    java.util.List<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo> processed,
                    StructurePlaceSettings settings) {
                if (waiting.isEmpty())
                    return processed;
                var out = new java.util.ArrayList<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo>(
                        processed.size());
                for (var info : processed) {
                    if (!waiting.contains(info.pos())) {
                        out.add(info);
                        continue;
                    }
                    boolean inRun = family.contains(info.pos().north()) || family.contains(info.pos().south())
                            || family.contains(info.pos().east()) || family.contains(info.pos().west());
                    var swapped = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.substitute(info.state(), info.pos(),
                            realm, lightsOn, inRun);
                    out.add(swapped == info.state() ? info
                            : new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                                    info.pos(), swapped, swapped.getBlock() == info.state().getBlock() ? info.nbt() : null));
                }
                return out;
            }

            @Override
            public com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor> codec() {
                return net.minecraft.world.level.levelgen.structure.templatesystem.NopProcessor.MAP_CODEC;
            }
        };
    }

    /**
     * A pack's block swaps for this building ({@code cityworld:schematic_fitout}): the block stored at a fit-out
     * position becomes the pack's. Placement turns it with the rest of the building, since the processor sees the
     * stored position and state; the stored block's own data (a dispenser's contents) goes with it.
     */
    private net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor fitOut(ServerLevelAccessor level,
            int nwX, int nwZ) {
        var fitOut = me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.forSchematic(name,
                me.daddychurchill.CityWorld.Support.MaterialTags.currentLook());
        var swaps = fitOut.blocks();
        var data = fitOut.data();
        // "wrap" (7.4): this placement stood as the pack's wrapper blocks, each told the block it stands in for. One
        // decision for the whole building, by where its corner stands, so every chunk of it agrees.
        var wrap = fitOut.wrap() != null && fitOut.wrap().applies(level.getLevel().getSeed(), String.valueOf(name), nwX, nwZ,
                me.daddychurchill.CityWorld.Support.MaterialTags.currentLook()) ? fitOut.wrap() : null;
        int wrapFrom = wrap == null ? 0 : groundLevelY + wrap.fromLayer();
        return new net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor() {
            @Override
            public net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo process(
                    net.minecraft.world.level.LevelReader reader, BlockPos target, BlockPos reference,
                    net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo raw,
                    net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo info,
                    StructurePlaceSettings settings,
                    net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate template) {
                var swapped = swaps.isEmpty() ? null : swaps.get(raw.pos());
                if (wrap != null && raw.pos().getY() >= wrapFrom) {
                    var stood = swapped != null ? swapped : info.state();
                    if (stood.isAir() || stood.is(net.minecraft.world.level.block.Blocks.STRUCTURE_VOID))
                        return info;
                    // as placed: vanilla turns the wrapper's own state, not what is written in its data
                    var turned = stood.mirror(settings.getMirror()).rotate(settings.getRotation());
                    CompoundTag told = new CompoundTag();
                    told.put("cityworld_wrapped", net.minecraft.nbt.NbtUtils.writeBlockState(turned));
                    return new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                            info.pos(), wrap.state(), told);
                }
                if (swapped == null)
                    return info;
                var own = data.get(raw.pos());
                return new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                        info.pos(), swapped, own == null ? null
                                : me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.placed(own, settings.getMirror(), settings.getRotation()));
            }

            /** (8.2) A line whose position the schematic leaves empty adds its block there; it went for nothing. */
            @Override
            public java.util.List<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo> finalizeProcessing(
                    ServerLevelAccessor world, BlockPos offset, BlockPos pos,
                    java.util.List<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo> originals,
                    java.util.List<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo> processed,
                    StructurePlaceSettings settings) {
                if (swaps.isEmpty() || wrap != null)
                    return processed;
                java.util.Set<BlockPos> bare = new java.util.HashSet<>(swaps.keySet());
                for (var raw : originals)
                    bare.remove(raw.pos());
                if (bare.isEmpty())
                    return processed;
                var out = new java.util.ArrayList<net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo>(processed);
                for (BlockPos at : bare) {
                    var own = data.get(at);
                    out.add(new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo(
                            StructureTemplate.calculateRelativePosition(settings, at).offset(offset), swaps.get(at),
                            own == null ? null : me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.placed(own,
                                    settings.getMirror(), settings.getRotation())));
                }
                return out;
            }

            @Override
            public com.mojang.serialization.MapCodec<? extends net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor> codec() {
                return net.minecraft.world.level.levelgen.structure.templatesystem.NopProcessor.MAP_CODEC;
            }
        };
    }

    /**
     * Hang a pack's item frames on this building ({@code cityworld:schematic_fitout}), for the part in one chunk:
     * same origin and turn as {@link #pasteChunk}. Run after decay, so a frame goes up only where its cell is still
     * clear and the wall behind it still stands.
     */
    public void hangFrames(ServerLevelAccessor level, int nwX, int groundY, int nwZ,
            int chunkMinX, int chunkMinZ, Rotation rotation, Mirror mirror) {
        var frames = me.daddychurchill.CityWorld.worldgen.SchematicFitOuts.forSchematic(name,
                me.daddychurchill.CityWorld.Support.MaterialTags.currentLook()).frames();
        if (frames.isEmpty())
            return;
        BlockPos origin = template.getZeroPositionWithTransform(new BlockPos(nwX, groundY - groundLevelY, nwZ), mirror, rotation);
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(rotation).setMirror(mirror);
        for (var f : frames) {
            BlockPos at = StructureTemplate.calculateRelativePosition(settings, f.pos()).offset(origin);
            if (at.getX() < chunkMinX || at.getX() > chunkMinX + 15 || at.getZ() < chunkMinZ || at.getZ() > chunkMinZ + 15)
                continue;
            net.minecraft.core.Direction out = rotation.rotate(mirror.mirror(f.facing()));
            BlockPos wall = at.relative(out.getOpposite());
            if (!level.getBlockState(at).canBeReplaced() || !level.getBlockState(wall).isFaceSturdy(level, wall, out))
                continue;
            var frame = f.glow()
                    ? new net.minecraft.world.entity.decoration.GlowItemFrame(level.getLevel(), at, out)
                    : new net.minecraft.world.entity.decoration.ItemFrame(level.getLevel(), at, out);
            frame.setSilent(true);
            frame.setItem(f.item().copy(), false); // false: no neighbour update through the real level (a deadlock)
            level.addFreshEntityWithPassengers(frame);
        }
    }

    /** The four quarter-turns, indexed by {@code odds.getRandomInt(4)} at placement time. */
    public static final Rotation[] ROTATIONS = {
            Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90 };

    /** Footprint width in chunks after {@code rotation} — X and Z swap for the 90°/270° turns. */
    public int footprintChunkX(Rotation rotation) {
        return swapsFootprint(rotation) ? chunkZ : chunkX;
    }

    /** Footprint depth in chunks after {@code rotation}. See {@link #footprintChunkX}. */
    public int footprintChunkZ(Rotation rotation) {
        return swapsFootprint(rotation) ? chunkX : chunkZ;
    }

    /** A quarter turn (90°/270°) exchanges the X and Z extents; 0°/180° leave them be. */
    public static boolean swapsFootprint(Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
    }

    /** For the self-test: the {@code Biome:} limit a sidecar of this text gives its build. */
    public static me.daddychurchill.CityWorld.worldgen.BiomeMatch biomesOfSidecar(String yml) {
        try {
            return Meta.parse(new java.io.ByteArrayInputStream(yml.getBytes(StandardCharsets.UTF_8))).biomes;
        } catch (IOException e) {
            return me.daddychurchill.CityWorld.worldgen.BiomeMatch.ANY;
        }
    }

    /** Parsed {@code .schematic.yml}; simple {@code key: value} lines, no YAML library needed. */
    private static final class Meta {
        int groundLevelY = 0;
        boolean flipableX = false;
        boolean flipableZ = false;
        double oddsOfAppearance = 0.1;
        me.daddychurchill.CityWorld.worldgen.BiomeMatch biomes = me.daddychurchill.CityWorld.worldgen.BiomeMatch.ANY;
        String biomeText = "";
        java.util.List<String> looks = new java.util.ArrayList<>();
        boolean decayable = true;
        double pristineChance = -1.0; // < 0 = use the world's oddsOfPristineBuilding
        boolean broadcastLocation = false;
        String title = null; // null = fall back to the file's own name
        boolean ocean = false;
        boolean keepAir = false;
        boolean anchor = false;
        String loot = null;
        java.util.List<String> noLoot = new java.util.ArrayList<>();
        final java.util.List<int[]> driveways = new java.util.ArrayList<>();
        final java.util.List<String> interior = new java.util.ArrayList<>();

        /** {@code "south 16-22, east, north 3"}: a side, then an optional block range along it. */
        void addDriveways(String val) {
            for (String item : val.split(",")) {
                String[] w = item.trim().toLowerCase(Locale.ROOT).split("\\s+");
                if (w.length == 0 || w[0].isEmpty())
                    continue;
                int side = switch (w[0]) {
                    case "north", "n" -> 0;
                    case "south", "s" -> 1;
                    case "east", "e" -> 2;
                    case "west", "w" -> 3;
                    default -> -1;
                };
                if (side < 0)
                    continue;
                int from = -1, to = -1;
                if (w.length > 1) {
                    String[] r = w[1].split("-", 2);
                    from = Integer.parseInt(r[0].trim());
                    to = r.length > 1 && !r[1].isBlank() ? Integer.parseInt(r[1].trim()) : from;
                }
                driveways.add(new int[] { side, from, to });
            }
        }

        static Meta parse(InputStream in) throws IOException {
            Meta m = new Meta();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#"))
                        continue;
                    int c = line.indexOf(':');
                    if (c < 0)
                        continue;
                    String key = line.substring(0, c).trim();
                    String val = cleanValue(line.substring(c + 1));
                    try {
                        switch (key) {
                            case "GroundLevelY" -> m.groundLevelY = Math.max(0, Integer.parseInt(val));
                            case "FlipableX" -> m.flipableX = Boolean.parseBoolean(val);
                            case "FlipableZ" -> m.flipableZ = Boolean.parseBoolean(val);
                            case "OddsOfAppearance" -> m.oddsOfAppearance = clamp01(Double.parseDouble(val));
                            case "Decayable" -> m.decayable = Boolean.parseBoolean(val);
                            case "PristineChance" -> m.pristineChance = clamp01(Double.parseDouble(val));
                            case "BroadcastLocation" -> m.broadcastLocation = Boolean.parseBoolean(val);
                            case "Title" -> m.title = val;
                            case "Ocean" -> m.ocean = Boolean.parseBoolean(val);
                            case "KeepAir" -> m.keepAir = Boolean.parseBoolean(val);
                            case "Anchor" -> m.anchor = Boolean.parseBoolean(val);
                            case "Loot" -> m.loot = val;
                            case "NoLoot" -> {
                                for (String name : val.split(","))
                                    if (!name.isBlank())
                                        m.noLoot.add(name.trim().toLowerCase(Locale.ROOT));
                            }
                            case "Biome", "Biomes" -> {
                                // the raw value: a tag starts with '#', which cleanValue would cut as a comment
                                // (a comment here is a '#' standing alone or followed by a space); lines add up
                                m.biomeText += " " + line.substring(c + 1).split("\\s#(\\s|$)", 2)[0];
                                m.biomes = me.daddychurchill.CityWorld.worldgen.BiomeMatch.parse(m.biomeText);
                            }
                            case "Look", "Looks", "Style", "Styles" -> {
                                for (String name : val.replace("[", "").replace("]", "").split("[,\\s]+"))
                                    if (!name.isBlank())
                                        m.looks.add(name.trim().replace("\"", "").replace("'", ""));
                            }
                            case "Driveway", "Driveways" -> m.addDriveways(val);
                            case "Interior", "Interiors" -> {
                                for (String use : val.replace("[", "").replace("]", "").split("[,\\s]+"))
                                    if (!use.isBlank())
                                        m.interior.add(use.indexOf(':') < 0 ? "cityworld:" + use.toLowerCase(Locale.ROOT)
                                                : use.toLowerCase(Locale.ROOT));
                            }
                            default -> { /* ignore unknown keys */ }
                        }
                    } catch (NumberFormatException ignored) {
                        // keep the default for a malformed value
                    }
                }
            }
            return m;
        }

        private static double clamp01(double v) {
            return Math.max(0.0, Math.min(1.0, v));
        }

        /**
         * Normalise a sidecar value the way a YAML-habituated author expects: honour quoting (so
         * {@code Decayable: "true"} parses as true rather than silently inverting through
         * {@code Boolean.parseBoolean("\"true\"")}), and drop an inline {@code #} comment — quoted
         * values keep everything inside the quotes, unquoted ones cut at the first {@code " #"}.
         * Applied to every key at extraction, not per key.
         */
        private static String cleanValue(String v) {
            v = v.trim();
            if (v.length() >= 2 && (v.charAt(0) == '"' || v.charAt(0) == '\'')) {
                int end = v.indexOf(v.charAt(0), 1);
                if (end > 0)
                    return v.substring(1, end);
            }
            int hash = v.indexOf(" #");
            if (hash >= 0)
                v = v.substring(0, hash);
            return v.trim();
        }
    }
}
