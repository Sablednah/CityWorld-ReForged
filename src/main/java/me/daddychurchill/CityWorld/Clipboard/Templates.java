package me.daddychurchill.CityWorld.Clipboard;

import java.util.Set;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.SharedConstants;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Shared helpers for turning a parsed schematic into a {@link StructureTemplate}.
 *
 * <p>The key one is {@link #build}: it runs the raw structure NBT through the vanilla structure
 * <b>data-fixer</b> before loading, so a schematic saved in an older version (renamed blocks, old item
 * ids in containers, ...) is upgraded to the current version rather than losing those blocks to air.
 * This is why the parsers hand over the palette as {@code {Name, Properties}} tags rather than
 * already-resolved {@code BlockState}s — resolving happens <em>after</em> the fix, inside
 * {@code StructureTemplate.load}.
 */
public final class Templates {

    private Templates() {}

    /** Block names that are "air" in every version (never renamed) — skipped so builds overlay terrain. */
    private static final Set<String> AIR = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:void_air");

    public static boolean isAir(String blockName) {
        return blockName == null || AIR.contains(blockName);
    }

    /** The block name (before any {@code [properties]}) of a WorldEdit-style block-state string. */
    public static String nameOf(String stateDescriptor) {
        int bracket = stateDescriptor.indexOf('[');
        return bracket < 0 ? stateDescriptor : stateDescriptor.substring(0, bracket);
    }

    /** Parse a {@code minecraft:foo[a=b,c=d]} descriptor into a {@code {Name, Properties}} palette tag. */
    public static CompoundTag blockStateToTag(String descriptor) {
        CompoundTag tag = new CompoundTag();
        int bracket = descriptor.indexOf('[');
        if (bracket < 0) {
            tag.putString("Name", descriptor);
            return tag;
        }
        tag.putString("Name", descriptor.substring(0, bracket));
        int end = descriptor.lastIndexOf(']');
        CompoundTag props = new CompoundTag();
        for (String kv : descriptor.substring(bracket + 1, end < 0 ? descriptor.length() : end).split(",")) {
            int eq = kv.indexOf('=');
            if (eq > 0)
                props.putString(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
        }
        if (!props.isEmpty())
            tag.put("Properties", props);
        return tag;
    }

    /**
     * Data-fix (if the schematic is from an older version) then load a vanilla structure tag
     * ({@code size}/{@code palette}/{@code blocks}/{@code entities}) into a template. Unless
     * {@code keepAir}, recorded air entries are stripped first — a structure-block export records
     * explicit air for its whole bounding box, and placing that stamps an air cuboid over the terrain
     * around the build; stripping matches what every other schematic format's reader does by default.
     */
    public static StructureTemplate build(CompoundTag structureTag, int dataVersion, HolderGetter<Block> blocks,
            boolean keepAir) {
        CompoundTag tag = structureTag;
        if (dataVersion > 0 && dataVersion < SharedConstants.WORLD_VERSION) {
            try {
                tag = DataFixTypes.STRUCTURE.updateToCurrentVersion(DataFixers.getDataFixer(), structureTag, dataVersion);
            } catch (Exception e) {
                CityWorldMod.LOGGER.warn("Templates: data-fix from version {} failed; loading as-is", dataVersion, e);
                tag = structureTag;
            }
        }
        // a block this game does not have (a schematic from a newer Minecraft): its stand-in, and a line in the log
        tag = StandIns.apply(tag, dataVersion, blocks);
        if (!keepAir)
            stripAir(tag);
        StructureTemplate template = new StructureTemplate();
        template.load(blocks, tag);
        return template;
    }

    /** Remove air block entries from a structure tag in place (palette indices stay valid — only the
     *  {@code blocks} list is filtered). Handles the common single-{@code palette} shape; the rare
     *  multi-{@code palettes} shape is left alone (all palettes share one blocks list, so a safe filter
     *  would need every palette's index to agree on airness — not worth it for hand-dropped files). */
    private static void stripAir(CompoundTag tag) {
        ListTag palette = tag.getList("palette").orElse(null);
        ListTag blocks = tag.getList("blocks").orElse(null);
        if (palette == null || blocks == null)
            return;
        Set<Integer> air = new java.util.HashSet<>();
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag state = palette.getCompoundOrEmpty(i); // "Name" from our parsers, "id" in a 26.3 .nbt
            String name = state.getString("Name").or(() -> state.getString("id")).orElse(null);
            if (isAir(name))
                air.add(i);
        }
        if (air.isEmpty())
            return;
        ListTag kept = new ListTag();
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag entry = blocks.getCompoundOrEmpty(i);
            if (!air.contains(entry.getInt("state").orElse(-1)))
                kept.add(entry);
        }
        tag.put("blocks", kept);
    }

    /** A template's cells: a palette, and for each cell ({@code (y * sizeZ + z) * sizeX + x}) the entry in it, -1 for air. */
    public record Cells(java.util.List<net.minecraft.world.level.block.state.BlockState> palette, short[] at) {
    }

    /** What a template is made of, read as {@link #solidCells} reads it. */
    public static Cells cells(StructureTemplate template) {
        int sizeX = template.getSize().getX(), sizeY = template.getSize().getY(), sizeZ = template.getSize().getZ();
        short[] at = new short[sizeX * sizeY * sizeZ];
        java.util.Arrays.fill(at, (short) -1);
        java.util.List<net.minecraft.world.level.block.state.BlockState> states = new java.util.ArrayList<>();
        CompoundTag tag = template.save(new CompoundTag());
        ListTag palette = tag.getList("palette").orElse(null);
        ListTag blocks = tag.getList("blocks").orElse(null);
        if (palette == null || blocks == null)
            return new Cells(states, at);
        for (int i = 0; i < palette.size(); i++)
            states.add(net.minecraft.nbt.NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK,
                    palette.getCompoundOrEmpty(i)));
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag entry = blocks.getCompoundOrEmpty(i);
            int state = entry.getInt("state").orElse(-1);
            ListTag pos = entry.getList("pos").orElse(null);
            if (state < 0 || state >= states.size() || states.get(state).isAir() || pos == null || pos.size() < 3)
                continue;
            int x = pos.getIntOr(0, -1), y = pos.getIntOr(1, -1), z = pos.getIntOr(2, -1);
            if (x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ)
                at[(y * sizeZ + z) * sizeX + x] = (short) state;
        }
        return new Cells(states, at);
    }

    /**
     * Which cells of a template hold a block that is not air, as a bit per cell indexed
     * {@code (y * sizeZ + z) * sizeX + x} — read from the template's own saved form (palette + blocks), the one
     * shape every schematic reader produces. A template stripped of its air has no entry for an air cell at all.
     */
    public static java.util.BitSet solidCells(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate template) {
        int sizeX = template.getSize().getX(), sizeY = template.getSize().getY(), sizeZ = template.getSize().getZ();
        java.util.BitSet solid = new java.util.BitSet(sizeX * sizeY * sizeZ);
        CompoundTag tag = template.save(new CompoundTag());
        ListTag palette = tag.getList("palette").orElse(null);
        ListTag blocks = tag.getList("blocks").orElse(null);
        if (palette == null || blocks == null)
            return solid;
        boolean[] air = new boolean[palette.size()];
        for (int i = 0; i < palette.size(); i++) {
            // a template's own save is 26.3's form, {id, properties}; "Name" is what our parsers hand over
            CompoundTag entry = palette.getCompoundOrEmpty(i);
            air[i] = isAir(entry.getString("id").or(() -> entry.getString("Name")).orElse(null));
        }
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag entry = blocks.getCompoundOrEmpty(i);
            int state = entry.getInt("state").orElse(-1);
            if (state < 0 || state >= air.length || air[state])
                continue;
            ListTag pos = entry.getList("pos").orElse(null);
            if (pos == null || pos.size() < 3)
                continue;
            int x = pos.getIntOr(0, -1), y = pos.getIntOr(1, -1), z = pos.getIntOr(2, -1);
            if (x >= 0 && x < sizeX && y >= 0 && y < sizeY && z >= 0 && z < sizeZ)
                solid.set((y * sizeZ + z) * sizeX + x);
        }
        return solid;
    }

    public static ListTag intList(int a, int b, int c) {
        ListTag list = new ListTag();
        list.add(IntTag.valueOf(a));
        list.add(IntTag.valueOf(b));
        list.add(IntTag.valueOf(c));
        return list;
    }
}
