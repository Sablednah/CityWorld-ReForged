package me.daddychurchill.CityWorld.Clipboard;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Reads a <b>WorldEdit "Sponge" {@code .schem}</b> (the common modern download format) and converts it
 * to a native {@link StructureTemplate} via {@link Templates} (which data-fixes older files).
 *
 * <p>The palette already names modern block states as strings (e.g.
 * {@code minecraft:deepslate_tile_wall[up=true,...]}); the block ids live in a varint-packed
 * {@code BlockData} array. Handles Sponge v2 (root-level palette/data) and v3 (nested under
 * {@code Blocks}). Block entities (chests, signs, pots, ...) are carried across.
 */
public final class SpongeSchematic {

    private final int width;
    private final int height;
    private final int length;
    private final int dataVersion;
    private final Map<Integer, String> palette; // id -> "minecraft:foo[props]"
    private final int[] indices;                // palette id per position, (y*length + z)*width + x
    private final ListTag blockEntities;

    private SpongeSchematic(int width, int height, int length, int dataVersion, Map<Integer, String> palette,
            int[] indices, ListTag blockEntities) {
        this.width = width;
        this.height = height;
        this.length = length;
        this.dataVersion = dataVersion;
        this.palette = palette;
        this.indices = indices;
        this.blockEntities = blockEntities;
    }

    public static SpongeSchematic read(InputStream in) throws IOException {
        CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        // v3 nests under "Schematic"; v2 does not — and this line's getCompound answers an EMPTY compound for a
        // missing key, not "absent", so a v2 file read as 0×0×0 here (the owner's midwich.schem, 2026-11-11)
        CompoundTag root = tag.contains("Schematic", net.minecraft.nbt.Tag.TAG_COMPOUND) ? tag.getCompound("Schematic") : tag;

        int w = root.getShort("Width");
        int h = root.getShort("Height");
        int l = root.getShort("Length");
        int dv = root.getInt("DataVersion");

        CompoundTag blocksTag = root.contains("Blocks", net.minecraft.nbt.Tag.TAG_COMPOUND) ? root.getCompound("Blocks") : null; // v3
        CompoundTag paletteTag;
        byte[] blockData;
        ListTag blockEntities;
        if (blocksTag != null) {
            paletteTag = blocksTag.getCompound("Palette");
            blockData = blocksTag.getByteArray("Data");
            blockEntities = blocksTag.getList("BlockEntities", net.minecraft.nbt.Tag.TAG_COMPOUND);
        } else {
            paletteTag = root.getCompound("Palette");
            blockData = root.getByteArray("BlockData");
            blockEntities = root.getList("BlockEntities", net.minecraft.nbt.Tag.TAG_COMPOUND);
        }

        Map<Integer, String> palette = new HashMap<>();
        for (String key : paletteTag.getAllKeys())
            palette.put(paletteTag.getInt(key), key);

        return new SpongeSchematic(w, h, l, dv, palette, decodeVarints(blockData, w * h * l), blockEntities);
    }

    /** Sponge {@code BlockData} is a stream of unsigned LEB128 varints, one palette id per block. */
    private static int[] decodeVarints(byte[] data, int count) {
        int[] out = new int[Math.max(count, 0)];
        int pos = 0, i = 0;
        while (i < data.length && pos < out.length) {
            int value = 0, shift = 0, b;
            do {
                b = data[i++] & 0xFF;
                value |= (b & 0x7F) << shift;
                shift += 7;
            } while ((b & 0x80) != 0 && i < data.length);
            out[pos++] = value;
        }
        return out;
    }

    public StructureTemplate toTemplate(HolderGetter<Block> blockGetter, boolean keepAir) {
        Map<Integer, CompoundTag> beByIndex = blockEntities(); // schematic-index -> block entity nbt

        ListTag paletteList = new ListTag();
        Map<String, Integer> paletteIndex = new HashMap<>();
        ListTag blockList = new ListTag();

        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    int flat = (y * length + z) * width + x;
                    String descriptor = palette.get(indices[flat]);
                    if (descriptor == null)
                        continue;
                    if (!keepAir && Templates.isAir(Templates.nameOf(descriptor)))
                        continue;
                    Integer idx = paletteIndex.get(descriptor);
                    if (idx == null) {
                        idx = paletteList.size();
                        paletteList.add(Templates.blockStateToTag(descriptor));
                        paletteIndex.put(descriptor, idx);
                    }
                    CompoundTag block = new CompoundTag();
                    block.put("pos", Templates.intList(x, y, z));
                    block.putInt("state", idx);
                    CompoundTag be = beByIndex.get(flat);
                    if (be != null)
                        block.put("nbt", be);
                    blockList.add(block);
                }
            }
        }

        CompoundTag tag = new CompoundTag();
        tag.put("size", Templates.intList(width, height, length));
        tag.put("palette", paletteList);
        tag.put("blocks", blockList);
        tag.put("entities", new ListTag());
        // this reader already applied its own keepAir filtering while building the tag
        return Templates.build(tag, dataVersion, blockGetter, true);
    }

    /** Block entities keyed by flat schematic index, in the modern {@code {id, ...}} shape. */
    private Map<Integer, CompoundTag> blockEntities() {
        Map<Integer, CompoundTag> out = new HashMap<>();
        for (int i = 0; i < blockEntities.size(); i++) {
            CompoundTag be = blockEntities.getCompound(i).copy();
            int[] pos = be.getIntArray("Pos");
            if (pos == null || pos.length != 3)
                continue;
            be.remove("Pos");
            // Sponge names the type "Id"; the structure loader/data-fixer want lowercase "id".
            if (be.contains("Id")) be.putString("id", be.getString("Id"));
            be.remove("Id");
            // Version 3 keeps a block entity's own data one level down, under "Data"; versions 1 and 2 keep it
            // beside Id and Pos. Left nested, a sign lost its words and a chest its contents (found 2026-11-27 with
            // the first version 3 file that had any: the Lamb of God church's name board came out blank).
            if (be.contains("Data", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                CompoundTag inner = be.getCompound("Data");
                be.remove("Data");
                for (String key : inner.getAllKeys())
                    be.put(key, inner.get(key).copy());
            }
            if (pos[0] < 0 || pos[0] >= width || pos[1] < 0 || pos[1] >= height || pos[2] < 0 || pos[2] >= length)
                continue;
            out.put((pos[1] * length + pos[2]) * width + pos[0], be);
        }
        return out;
    }
}
