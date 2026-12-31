package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.brigadier.StringReader;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A pack's changes to a schematic building, from data: {@code cityworld:schematic_fitout}, files at
 * {@code data/<ns>/cityworld/schematic_fitout/<name>.json}.
 *
 * <p>A file names the {@code schematic} it fits out (the file name without extension, e.g. {@code winchester}; every
 * copy of that name in every family) and carries {@code blocks} and {@code frames}, each at a {@code pos} in the
 * schematic's own coordinates as it is stored, before CityWorld turns it to fit its lot:
 * <ul>
 *   <li>a block line's {@code block} is a block state in {@code /setblock} syntax ({@code phoenix:phoenix[facing=east]},
 *       facing as stored). It replaces the block the schematic places there, or (8.2) stands where the schematic has
 *       none, and turns with the building.</li>
 *   <li>a frame line hangs an item frame ({@code "glow": true} for a glow frame) in the cell at {@code pos}, on the
 *       wall behind it, facing {@code facing} (as stored), holding {@code item} in {@code /give} syntax
 *       ({@code minecraft:diamond_sword[minecraft:custom_name='"Ed"']}). It is hung after decay, and only if the
 *       cell is still clear and the wall still stands.</li>
 * </ul>
 * The file and each line can carry {@code requires_mod}; anything whose mod is absent, or whose block or item does
 * not parse, is skipped (a bad line is logged once, when the world loads). A block line can carry its block entity's
 * data in {@code /setblock} form ({@code mts:fuelpump{packID:"mtsofficialpack",...}}), and {@code heading}: the name
 * of a number in that data holding a compass heading, turned with the building (see {@link Data}).
 */
public final class SchematicFitOuts {

    private SchematicFitOuts() {
    }

    public record BlockLine(BlockPos pos, String block, Optional<String> requiresMod, Optional<String> heading) {
        public static final Codec<BlockLine> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(BlockLine::pos),
                Codec.STRING.fieldOf("block").forGetter(BlockLine::block),
                Codec.STRING.optionalFieldOf("requires_mod").forGetter(BlockLine::requiresMod),
                Codec.STRING.optionalFieldOf("heading").forGetter(BlockLine::heading))
                .apply(i, BlockLine::new));
    }

    /**
     * A swapped block's own data ({@code /setblock}'s {@code {...}}): given to its block entity as placed. {@code heading}
     * names a number in it that is a compass heading in degrees (0 south, 90 east, 180 north, 270 west: how Immersive
     * Vehicles stores a decor's facing, {@code anglesy}), turned and mirrored with the building.
     */
    public record Data(net.minecraft.nbt.CompoundTag nbt, Optional<String> heading) {
    }

    public record FrameLine(BlockPos pos, Direction facing, String item, boolean glow, Optional<String> requiresMod) {
        public static final Codec<FrameLine> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(FrameLine::pos),
                Direction.CODEC.fieldOf("facing").forGetter(FrameLine::facing),
                Codec.STRING.fieldOf("item").forGetter(FrameLine::item),
                Codec.BOOL.optionalFieldOf("glow", false).forGetter(FrameLine::glow),
                Codec.STRING.optionalFieldOf("requires_mod").forGetter(FrameLine::requiresMod))
                .apply(i, FrameLine::new));
    }

    /**
     * {@code wrap} (7.4): the schematic pasted with every block above its ground layer replaced by {@code block}, a
     * block of the pack's with a block entity, which is handed the block it stands in for (as placed, turned with
     * the building) under {@code cityworld_wrapped}, in the form {@code /setblock} writes a block state's data:
     * {@code {Name:"minecraft:stone_bricks",Properties:{...}}}. What the wrapper does with it is the pack's affair:
     * a hologram of the statue, a ghost of the house, scaffolding round it. {@code odds} is the share of placements
     * that are wrapped (one roll a placement, by where it stands), {@code looks} the worlds it applies in (any, when
     * empty: {@code world.look}), {@code from_layer} the first layer wrapped, counted up from the ground layer
     * (1: the plinth's top and the paving stay real).
     */
    public record Wrap(String block, double odds, List<String> looks, int fromLayer) {
        public static final Codec<Wrap> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("block").forGetter(Wrap::block),
                Codec.doubleRange(0, 1).optionalFieldOf("odds", 1.0).forGetter(Wrap::odds),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(Wrap::looks),
                Codec.intRange(-64, 320).optionalFieldOf("from_layer", 1).forGetter(Wrap::fromLayer))
                .apply(i, Wrap::new));
    }

    /** A wrap, resolved: the wrapper's state, and the file's terms. */
    public record Wrapper(BlockState state, double odds, List<String> looks, int fromLayer) {
        /** Whether a placement with its north-west corner here, in a world of this seed and look, is wrapped. */
        public boolean applies(long worldSeed, String schematic, int nwX, int nwZ, String look) {
            if (!looks.isEmpty() && (look == null || !looks.contains(look)))
                return false;
            if (odds >= 1)
                return true;
            long seed = worldSeed ^ (schematic.hashCode() * 0x9E3779B97F4A7C15L) ^ (nwX * 341873128712L) ^ (nwZ * 132897987541L);
            return new java.util.Random(seed).nextDouble() < odds;
        }
    }

    /**
     * {@code leave_out} (7.4): the worlds this schematic is not built in, as style names and looks (what a
     * sidecar's {@code Look:} line takes). A pack's way of keeping one of CityWorld's own schematics, or another
     * pack's, out of its world: a look with every field under glass has no use for the bundled fields of crops
     * (owner, 2026-11-30: "there's some crop schematics as well, those can be switched off for cyberpunk").
     *
     * <p>{@code looks} (8.2): the worlds the file's blocks, frames and wrap are for, by their look
     * ({@code world.look}); empty, any world. In such a world they go over what the other files put in the same cells,
     * whatever their ids: a neon city's charging posts where another pack stands fuel pumps in the rest.</p>
     */
    public record FitOut(String schematic, Optional<String> requiresMod, List<BlockLine> blocks, List<FrameLine> frames,
            Optional<Wrap> wrap, List<String> leaveOut, List<String> looks) {
        public static final Codec<FitOut> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("schematic").forGetter(FitOut::schematic),
                Codec.STRING.optionalFieldOf("requires_mod").forGetter(FitOut::requiresMod),
                BlockLine.CODEC.listOf().optionalFieldOf("blocks", List.of()).forGetter(FitOut::blocks),
                FrameLine.CODEC.listOf().optionalFieldOf("frames", List.of()).forGetter(FitOut::frames),
                Wrap.CODEC.optionalFieldOf("wrap").forGetter(FitOut::wrap),
                Codec.STRING.listOf().optionalFieldOf("leave_out", List.of()).forGetter(FitOut::leaveOut),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(FitOut::looks))
                .apply(i, FitOut::new));
    }

    public static final ResourceKey<Registry<FitOut>> FIT_OUTS = ResourceKey
            .createRegistryKey(new ResourceLocation(CityWorldMod.MODID, "schematic_fitout"));

    /** A frame, resolved: where, facing which way (both as stored), and what it holds. */
    public record Frame(BlockPos pos, Direction facing, ItemStack item, boolean glow) {
    }

    /** One schematic's fit-out, resolved: block states by stored position, and frames. */
    public record Resolved(Map<BlockPos, BlockState> blocks, List<Frame> frames, Map<BlockPos, Data> data,
            Wrapper wrap) {
        public static final Resolved NONE = new Resolved(Map.of(), List.of(), Map.of(), null);

        public Resolved(Map<BlockPos, BlockState> blocks, List<Frame> frames, Map<BlockPos, Data> data) {
            this(blocks, frames, data, null);
        }
    }

    private static volatile Map<String, Resolved> bySchematic = Map.of();
    /** The same for a world of a look some file names ({@code looks}): the files for any world with that look's over them. */
    private static volatile Map<String, Map<String, Resolved>> byLook = Map.of();
    private static volatile Map<String, java.util.Set<String>> leftOut = Map.of();

    /**
     * Whether a pack leaves this schematic out of a world of this style or look ({@code leave_out}). The file's
     * {@code schematic} may end in {@code *}, for every schematic whose name starts so.
     */
    public static boolean leftOut(String schematic, String style, String look) {
        Map<String, java.util.Set<String>> all = leftOut;
        if (all.isEmpty() || schematic == null)
            return false;
        String key = schematic.toLowerCase(java.util.Locale.ROOT);
        for (Map.Entry<String, java.util.Set<String>> e : all.entrySet()) {
            String pattern = e.getKey();
            boolean named = pattern.endsWith("*") ? key.startsWith(pattern.substring(0, pattern.length() - 1))
                    : key.equals(pattern);
            if (named && ((style != null && e.getValue().contains(style.toLowerCase(java.util.Locale.ROOT)))
                    || (look != null && e.getValue().contains(look.toLowerCase(java.util.Locale.ROOT)))))
                return true;
        }
        return false;
    }

    /** Reads the registry off a loaded level. Files apply in id order, so a later file's block wins a shared cell. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<FitOut> registry = access.registryOrThrow(FIT_OUTS);
            List<Map.Entry<ResourceKey<FitOut>, FitOut>> files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            Map<String, java.util.Set<String>> outs = new HashMap<>();
            List<Fitted> any = new ArrayList<>();
            Map<String, List<Fitted>> theirs = new HashMap<>();
            int skipped = 0;
            for (Map.Entry<ResourceKey<FitOut>, FitOut> e : files) {
                FitOut file = e.getValue();
                String name = file.schematic().toLowerCase(java.util.Locale.ROOT);
                if (loaded(file.requiresMod()))
                    for (String world : file.leaveOut())
                        outs.computeIfAbsent(name, k -> new java.util.HashSet<>())
                                .add(world.trim().toLowerCase(java.util.Locale.ROOT));
                List<String> problems = new ArrayList<>();
                Resolved r = resolve(access, file, problems);
                if (file.looks().isEmpty())
                    any.add(new Fitted(name, r));
                for (String look : file.looks())
                    theirs.computeIfAbsent(look.trim().toLowerCase(java.util.Locale.ROOT), k -> new ArrayList<>())
                            .add(new Fitted(name, r));
                skipped += file.blocks().size() + file.frames().size() - r.blocks().size() - r.frames().size();
                for (String problem : problems)
                    if (WARNED.add(e.getKey().location() + " " + problem)) // once a game, not once per level
                        CityWorldMod.LOGGER.warn("CityWorld fit-out {}: {}", e.getKey().location(), problem);
            }
            Map<String, Resolved> resolved = together(any);
            Map<String, Map<String, Resolved>> looks = new HashMap<>();
            theirs.forEach((look, fitted) -> {
                List<Fitted> both = new ArrayList<>(any);
                both.addAll(fitted);
                looks.put(look, together(both));
            });
            bySchematic = resolved;
            byLook = Map.copyOf(looks);
            leftOut = Map.copyOf(outs);
            if (!files.isEmpty() && WARNED.add("summary " + files.size() + " " + resolved.size() + " " + skipped))
                CityWorldMod.LOGGER.info("CityWorld fit-outs: {} file(s) for {} schematic(s), {} line(s) skipped",
                        files.size(), resolved.size(), skipped);
        } catch (RuntimeException e) {
            CityWorldMod.LOGGER.warn("CityWorld fit-outs: could not read the registry: {}", e.toString());
        }
    }

    /** One file's part, resolved, and the schematic it is for (in lower case). */
    private record Fitted(String schematic, Resolved part) {
    }

    /** The files' parts put together by schematic, in the order given: a later part's block wins a shared cell. */
    private static Map<String, Resolved> together(List<Fitted> files) {
        Map<String, Map<BlockPos, BlockState>> blocks = new HashMap<>();
        Map<String, List<Frame>> frames = new HashMap<>();
        Map<String, Map<BlockPos, Data>> data = new HashMap<>();
        Map<String, Wrapper> wraps = new HashMap<>();
        for (Fitted file : files) {
            Resolved r = file.part();
            String name = file.schematic();
            Map<BlockPos, Data> theirData = data.computeIfAbsent(name, k -> new HashMap<>());
            theirData.keySet().removeAll(r.blocks().keySet()); // a later file's block takes its own data or none
            blocks.computeIfAbsent(name, k -> new HashMap<>()).putAll(r.blocks());
            theirData.putAll(r.data());
            frames.computeIfAbsent(name, k -> new ArrayList<>()).addAll(r.frames());
            if (r.wrap() != null)
                wraps.put(name, r.wrap()); // a later file's wrap is the one
        }
        Map<String, Resolved> out = new HashMap<>();
        for (String name : blocks.keySet())
            if (!blocks.get(name).isEmpty() || !frames.get(name).isEmpty() || wraps.containsKey(name))
                out.put(name, new Resolved(Map.copyOf(blocks.get(name)), List.copyOf(frames.get(name)),
                        Map.copyOf(data.get(name)), wraps.get(name)));
        return Map.copyOf(out);
    }

    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * One file's lines, resolved: those whose mod is absent are left out quietly, those whose block or item does not
     * parse are left out and described in {@code problems}.
     */
    public static Resolved resolve(RegistryAccess access, FitOut f, List<String> problems) {
        if (!loaded(f.requiresMod()))
            return Resolved.NONE;
        var blockLookup = access.lookupOrThrow(Registries.BLOCK);
        var itemLookup = access.lookupOrThrow(Registries.ITEM);
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        Map<BlockPos, Data> data = new HashMap<>();
        List<Frame> frames = new ArrayList<>();
        for (BlockLine b : f.blocks()) {
            if (!loaded(b.requiresMod()))
                continue;
            try {
                var parsed = BlockStateParser.parseForBlock(blockLookup, b.block(), true);
                blocks.put(b.pos().immutable(), parsed.blockState());
                if (parsed.nbt() != null)
                    data.put(b.pos().immutable(), new Data(parsed.nbt(), b.heading()));
            } catch (Exception ex) {
                problems.add("block '" + b.block() + "' at " + b.pos().toShortString() + ": " + ex.getMessage());
            }
        }
        for (FrameLine fr : f.frames()) {
            if (!loaded(fr.requiresMod()))
                continue;
            try {
                ItemParser.ItemResult parsed = ItemParser.parseForItem(itemLookup, new StringReader(fr.item()));
                ItemStack stack = new ItemStack(parsed.item(), 1);
                if (parsed.nbt() != null)
                    stack.setTag(parsed.nbt()); // 1.20.1's /give takes NBT: id{...}
                frames.add(new Frame(fr.pos().immutable(), fr.facing(), stack, fr.glow()));
            } catch (Exception ex) {
                problems.add("item '" + fr.item() + "' at " + fr.pos().toShortString() + ": " + ex.getMessage());
            }
        }
        Wrapper wrapper = null;
        if (f.wrap().isPresent()) {
            Wrap w = f.wrap().get();
            try {
                BlockState state = BlockStateParser.parseForBlock(blockLookup, w.block(), false).blockState();
                if (state.hasBlockEntity())
                    wrapper = new Wrapper(state, w.odds(), List.copyOf(w.looks()), w.fromLayer());
                else
                    problems.add("wrap block '" + w.block() + "' has no block entity to hand the wrapped block to");
            } catch (Exception ex) {
                problems.add("wrap block '" + w.block() + "': " + ex.getMessage());
            }
        }
        return new Resolved(Map.copyOf(blocks), List.copyOf(frames), Map.copyOf(data), wrapper);
    }

    private static boolean loaded(Optional<String> mod) {
        return mod.map(m -> me.daddychurchill.CityWorld.platform.Platform.isModLoaded(m)).orElse(true);
    }

    /**
     * The data a swap carries, as placed: a copy, its {@code heading} turned as the building is — mirrored first, then
     * rotated, as vanilla places a template. A heading's forward is (sin h, cos h) in (x, z).
     */
    public static net.minecraft.nbt.CompoundTag placed(Data d, net.minecraft.world.level.block.Mirror mirror,
            net.minecraft.world.level.block.Rotation rotation) {
        net.minecraft.nbt.CompoundTag nbt = d.nbt().copy();
        if (d.heading().isEmpty() || !nbt.contains(d.heading().get()))
            return nbt;
        String key = d.heading().get();
        double h;
        try { // SNBT of any number (270.0d, 90f, 180): read it the same way on every version
            h = Double.parseDouble(String.valueOf(nbt.get(key)).replaceAll("[dDfFbBsSlL]$", ""));
        } catch (NumberFormatException e) {
            return nbt;
        }
        if (mirror == net.minecraft.world.level.block.Mirror.LEFT_RIGHT) // z flips
            h = 180 - h;
        else if (mirror == net.minecraft.world.level.block.Mirror.FRONT_BACK) // x flips
            h = -h;
        h -= switch (rotation) {
            case CLOCKWISE_90 -> 90;
            case CLOCKWISE_180 -> 180;
            case COUNTERCLOCKWISE_90 -> 270;
            default -> 0;
        };
        nbt.putDouble(key, ((h % 360) + 360) % 360);
        return nbt;
    }

    /**
     * The fit-out for a schematic by its name, or {@link Resolved#NONE}. A file whose {@code schematic} ends in
     * {@code *} is for every schematic whose name starts so ({@code statue_*}: every statue built from a skin),
     * where no file names the schematic itself; the longest such start wins. {@code look}: the world's
     * ({@code world.look}), or null.
     */
    public static Resolved forSchematic(String name, String look) {
        if (name == null)
            return Resolved.NONE;
        String key = name.toLowerCase(java.util.Locale.ROOT);
        Map<String, Resolved> all = look == null ? bySchematic
                : byLook.getOrDefault(look.toLowerCase(java.util.Locale.ROOT), bySchematic);
        Resolved exact = all.get(key);
        if (exact != null)
            return exact;
        Resolved found = Resolved.NONE;
        int longest = -1;
        for (Map.Entry<String, Resolved> e : all.entrySet()) {
            String pattern = e.getKey();
            if (pattern.endsWith("*") && pattern.length() - 1 > longest && key.startsWith(pattern.substring(0, pattern.length() - 1))) {
                found = e.getValue();
                longest = pattern.length() - 1;
            }
        }
        return found;
    }

    /** How many schematics have a fit-out (the self-test reports it). */
    public static int count() {
        return bySchematic.size();
    }
}
