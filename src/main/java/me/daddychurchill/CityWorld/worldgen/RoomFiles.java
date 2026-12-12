package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.Support.FurnitureTags;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Rooms as data (7.4, registry {@code cityworld:room}; GitHub issue #11, ROOM-TEMPLATES-PLAN.md): a room laid out by a
 * file, from a structure template, a list of pieces, or both, offered beside CityWorld's own rooms.
 *
 * <pre>
 * { "for": ["study", "flat"], "weight": 2, "size": [3, 3], "requires": ["yuushya"],
 *   "template": "mypack:rooms/reading_corner",
 *   "pieces": [ { "pool": "cityworld:furniture/desk", "at": "wall", "facing": "out" },
 *               { "block": "yuushya:gaming_chair", "cell": [1, 0, 1], "facing": "wall" } ],
 *   "keep_clear": [[1, 2]] }
 * </pre>
 *
 * <p>A room is seen from inside, facing its wall: {@code u} runs along the wall from the left, {@code v} away from it
 * (0 against the wall). A template is built with its front facing north and its back row (the largest z) against the
 * wall, as a spawn's structure is, and stands centred on the wall. Every cell a room fills must be open floor that
 * nothing keeps clear: a stairwell, a doorway (cut, or one an interior wall may still be given) or a cell beside a
 * door. A room whose template or {@code required} piece cannot stand is not drawn, and CityWorld's own room is.
 *
 * <p>Which room a place gets is decided from the seed and the place alone: CityWorld's own rooms of that kind weigh
 * as many as they are (a house room, {@link #HOUSE_WEIGHT}), each file its {@code weight}. With no file for a kind
 * nothing is rolled, and an untouched world draws what it drew.
 */
public final class RoomFiles {

    private RoomFiles() {}

    /** What CityWorld's own furnishing of a house room weighs against the files offered for it. */
    public static final int HOUSE_WEIGHT = 3;

    public record Piece(Optional<String> pool, Optional<String> block, String at, Optional<List<Integer>> cell, int y,
            String facing, double chance, int count, boolean required, boolean backed, Optional<Spawns.Trail> trail) {
        public static final Codec<Piece> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("pool").forGetter(Piece::pool),
                Codec.STRING.optionalFieldOf("block").forGetter(Piece::block),
                Codec.STRING.optionalFieldOf("at", "any").forGetter(Piece::at),
                Codec.INT.listOf().optionalFieldOf("cell").forGetter(Piece::cell),
                Codec.intRange(0, 3).optionalFieldOf("y", 0).forGetter(Piece::y),
                Codec.STRING.optionalFieldOf("facing", "out").forGetter(Piece::facing),
                Codec.doubleRange(0, 1).optionalFieldOf("chance", 1.0).forGetter(Piece::chance),
                Codec.intRange(1, 16).optionalFieldOf("count", 1).forGetter(Piece::count),
                Codec.BOOL.optionalFieldOf("required", true).forGetter(Piece::required),
                // (7.6) only with a wall behind it, the other way from the way it looks: a room's "wall" is the
                // side its furniture is set against, and an office floor has no wall there one time in three
                // (somebody slumped against nothing, a suit on its hook in mid air)
                Codec.BOOL.optionalFieldOf("backed", false).forGetter(Piece::backed),
                // (7.6) a line over the floor from the piece, as a spawn file's: blood from somebody's remains
                Spawns.Trail.CODEC.optionalFieldOf("trail").forGetter(Piece::trail))
                .apply(i, Piece::new));
    }

    public record Room(List<String> uses, int weight, List<Integer> size, String builtin, List<String> requires,
            List<String> looks, List<String> styles, List<String> districts, Optional<String> template,
            List<Piece> pieces, List<List<Integer>> keepClear, double chance) {
        public static final Codec<Room> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.listOf().fieldOf("for").forGetter(Room::uses),
                Codec.intRange(0, 1000).optionalFieldOf("weight", 1).forGetter(Room::weight),
                Codec.INT.listOf().optionalFieldOf("size", List.of(1, 1)).forGetter(Room::size),
                Codec.STRING.optionalFieldOf("builtin", "keep").forGetter(Room::builtin),
                Codec.STRING.listOf().optionalFieldOf("requires", List.of()).forGetter(Room::requires),
                Codec.STRING.listOf().optionalFieldOf("looks", List.of()).forGetter(Room::looks),
                Codec.STRING.listOf().optionalFieldOf("styles", List.of()).forGetter(Room::styles),
                Codec.STRING.listOf().optionalFieldOf("districts", List.of()).forGetter(Room::districts),
                Codec.STRING.optionalFieldOf("template").forGetter(Room::template),
                Piece.CODEC.listOf().optionalFieldOf("pieces", List.of()).forGetter(Room::pieces),
                Codec.INT.listOf().listOf().optionalFieldOf("keep_clear", List.of()).forGetter(Room::keepClear),
                // (7.6) how often the file is drawn where it is the one chosen, CityWorld's own room the rest of
                // the time: a weight cannot go below one of CityWorld's own rooms, and a laboratory in one office
                // in four of a town was a town of laboratories
                Codec.doubleRange(0, 1).optionalFieldOf("chance", 1.0).forGetter(Room::chance))
                .apply(i, Room::new));
    }

    public static final ResourceKey<Registry<Room>> ROOMS = ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "room"));

    private record Bound(String id, Room room) {}

    private static volatile List<Bound> bound = List.of();

    /** Reads the registry off a loaded level: the files whose mods and blocks are here, in id order. */
    public static void bind(RegistryAccess access) {
        try {
            Registry<Room> registry = access.registryOrThrow(ROOMS);
            var files = new ArrayList<>(registry.entrySet());
            files.sort(Comparator.comparing(e -> e.getKey().location().toString()));
            Set<String> namespaces = new HashSet<>();
            for (var key : BuiltInRegistries.BLOCK.keySet())
                namespaces.add(key.getNamespace());
            List<Bound> kept = new ArrayList<>();
            for (var e : files) {
                Room r = e.getValue();
                if (r.weight() <= 0 || !namespaces.containsAll(r.requires()))
                    continue;
                boolean blocks = true;
                for (Piece p : r.pieces())
                    if (p.block().isPresent() && blockOf(p.block().get()) == null)
                        blocks = false;
                if (blocks && (r.template().isPresent() || !r.pieces().isEmpty()))
                    kept.add(new Bound(e.getKey().location().toString(), r));
            }
            bound = List.copyOf(kept);
            if (!kept.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld rooms: {} file(s)", kept.size());
        } catch (RuntimeException e) {
            bound = List.of();
            CityWorldMod.LOGGER.warn("CityWorld rooms: could not read the registry: {}", e.toString());
        }
    }

    /** How many files are bound. */
    public static int count() {
        return bound.size();
    }

    private static Block blockOf(String id) {
        try {
            return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).filter(b -> !b.defaultBlockState().isAir())
                    .orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * What CityWorld's room providers are, as a room file names them: a building's kind of floor, then a narrower
     * name where one floor kind has several. Kept to the old names only where they already said what the room is.
     */
    private static final Map<String, List<String>> USES = Map.ofEntries(
            Map.entry("ApartmentWithFlats", List.of("flat")),
            Map.entry("BuriedWithRandom", List.of("bunker")),
            Map.entry("BusinessWithBooks", List.of("business", "business/library")),
            Map.entry("BusinessWithCafe", List.of("business", "cafe")),
            Map.entry("BusinessWithManufacturing", List.of("business", "business/workshop")),
            Map.entry("BusinessWithStock", List.of("business", "stockroom")),
            Map.entry("CivicWithClassrooms", List.of("civic", "school")),
            Map.entry("CivicWithCourtrooms", List.of("civic", "courthouse")),
            Map.entry("CivicWithOffices", List.of("civic", "civic/office")),
            Map.entry("FactoryWithStuff", List.of("factory")),
            Map.entry("LibraryWithAllBooks", List.of("library", "library/stacks")),
            Map.entry("LibraryWithLounges", List.of("library", "library/lounge")),
            Map.entry("LibraryWithMostlyBooks", List.of("library", "library/stacks")),
            Map.entry("LibraryWithNoBooks", List.of("library", "library/reading")),
            Map.entry("LibraryWithRandom", List.of("library")),
            Map.entry("LibraryWithSomeBooks", List.of("library")),
            Map.entry("OfficeWithCubicles", List.of("office", "office/open_plan")),
            Map.entry("OfficeWithLounges", List.of("office", "office/lounge")),
            Map.entry("OfficeWithRandom", List.of("office")),
            Map.entry("OfficeWithRooms", List.of("office", "office/private")),
            Map.entry("StationWithBunks", List.of("station", "station/bunks")),
            Map.entry("StationWithCells", List.of("station", "station/cells")),
            Map.entry("StoreWithBooks", List.of("store", "store/books")),
            Map.entry("StoreWithRandom", List.of("store")),
            Map.entry("StoreWithRegisters", List.of("store", "store/tills")),
            Map.entry("WarehouseWithBooks", List.of("warehouse")),
            Map.entry("WarehouseWithBoxes", List.of("warehouse", "warehouse/boxes")),
            Map.entry("WarehouseWithChests", List.of("warehouse", "warehouse/chests")),
            Map.entry("WarehouseWithRandom", List.of("warehouse")),
            Map.entry("WarehouseWithStacks", List.of("warehouse", "warehouse/stacks")),
            Map.entry("WorkshopWithBenches", List.of("workshop")));

    /** The names a room provider answers to (none for a provider of empty rooms). */
    public static List<String> usesOf(Object provider) {
        if (provider instanceof me.daddychurchill.CityWorld.Rooms.Populators.FileRooms files)
            return List.of(files.use());
        return provider == null ? List.of() : USES.getOrDefault(provider.getClass().getSimpleName(), List.of());
    }

    private static boolean contains(List<String> list, String value) {
        for (String s : list)
            if (s.equalsIgnoreCase(value))
                return true;
        return false;
    }

    private static boolean namesAny(List<String> wanted, List<String> uses) {
        for (String w : wanted)
            if (w.equalsIgnoreCase("any") || contains(uses, w))
                return true;
        return false;
    }

    /** One number from the seed and a place, mixed (splitmix64). */
    public static long mix(long seed, long... parts) {
        long h = seed;
        for (long p : parts) {
            h ^= p * 0x9E3779B97F4A7C15L;
            h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
            h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
            h ^= h >>> 31;
        }
        return h;
    }

    /** A number in [0, 1) from a mixed one. */
    public static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }

    // ---- choosing --------------------------------------------------------------------------------------------

    private static List<Bound> candidates(CityWorldGenerator generator, List<String> uses, int along, int deep) {
        List<Bound> files = bound;
        if (files.isEmpty() || uses.isEmpty() || !generator.getSettings().interiors.roomFiles())
            return List.of();
        String look = Palettes.lookOf(generator), district = Palettes.drawingDistrict();
        List<Bound> out = new ArrayList<>();
        for (Bound b : files) {
            Room r = b.room();
            if (!namesAny(r.uses(), uses))
                continue;
            int w = r.size().isEmpty() ? 1 : r.size().get(0), d = r.size().size() < 2 ? w : r.size().get(1);
            if (w > along || d > deep)
                continue;
            if (!r.looks().isEmpty() && (look == null || !contains(r.looks(), look)))
                continue;
            if (!r.styles().isEmpty() && !contains(r.styles(), generator.styleHere().name()))
                continue;
            if (!r.districts().isEmpty() && (district == null || !contains(r.districts(), district)))
                continue;
            out.add(b);
        }
        return out;
    }

    /** The file this place takes, or null for CityWorld's own room. */
    private static Bound choose(List<Bound> offered, int builtins, long key) {
        int total = 0;
        boolean replace = false;
        for (Bound b : offered) {
            total += b.room().weight();
            replace |= b.room().builtin().equalsIgnoreCase("replace");
        }
        int own = replace ? 0 : builtins;
        if (total <= 0)
            return null;
        int roll = (int) (unit(key) * (total + own));
        if (roll < own)
            return null;
        roll -= own;
        for (Bound b : offered) {
            roll -= b.room().weight();
            if (roll < 0)
                return b.room().chance() >= 1.0 || unit(mix(key, 0x6368616E6365L)) < b.room().chance() ? b : null;
        }
        return null;
    }

    /**
     * A room of a building's floor (a grid room, three by three), with its wall on {@code wall}: drawn from a file
     * when this place takes one and it fits. True when it was; false for CityWorld's own room.
     */
    private static final java.util.Set<String> UNANSWERED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static boolean drawGridRoom(CityWorldGenerator generator, RealBlocks chunk, Object provider, int builtins,
            int x, int y, int z, int width, int height, int depth, BlockFace wall, BiPredicate<Integer, Integer> keep) {
        boolean ns = wall == BlockFace.NORTH || wall == BlockFace.SOUTH;
        List<Bound> offered = candidates(generator, usesOf(provider), ns ? width : depth, ns ? depth : width);
        boolean filesOnly = provider instanceof me.daddychurchill.CityWorld.Rooms.Populators.FileRooms;
        if (offered.isEmpty()) {
            if (filesOnly && generator.getSettings().interiors.roomFiles() && UNANSWERED.add(usesOf(provider).get(0)))
                CityWorldMod.LOGGER.warn("CityWorld rooms: a building kind furnishes floors with \"{}\", but no room file is for it (its rooms are left bare)",
                        usesOf(provider).get(0));
            return false;
        }
        long key = mix(generator.getWorldSeed(), 0x726F6F6DL, chunk.getBlockX(x), y, chunk.getBlockZ(z));
        // an interior made only of files: CityWorld's own rooms weigh nothing there
        Bound b = choose(offered, filesOnly ? 0 : Math.max(1, builtins), key);
        if (b == null)
            return false;
        Frame f = new Frame(x, z, x + width - 1, z + depth - 1, y, height, wall);
        return draw(generator, chunk, b.room(), f, new Odds(mix(key, 1)), keep);
    }

    /**
     * A room that is neither a building's grid room nor a house's (7.6: a vault's): a box of open floor
     * ({@code x1}..{@code x2}, {@code z1}..{@code z2}, inclusive) with real walls on {@code walls} only, tried
     * against each of them from a random one. {@code builtins} is what CityWorld's own furnishing of it weighs;
     * the choice is keyed by ({@code keyX}, {@code y}, {@code keyZ}), so the parts of one room drawn from several
     * chunks take the same file. True when a file drew it.
     */
    public static boolean drawNamedRoom(CityWorldGenerator generator, RealBlocks chunk, List<String> uses, int builtins,
            int x1, int x2, int y, int z1, int z2, int height, List<BlockFace> walls, long keyX, long keyZ,
            BiPredicate<Integer, Integer> keep) {
        int w = x2 - x1 + 1, d = z2 - z1 + 1;
        if (w < 1 || d < 1 || walls.isEmpty())
            return false;
        List<Bound> offered = candidates(generator, uses, Math.max(w, d), Math.max(w, d));
        if (offered.isEmpty())
            return false;
        long key = mix(generator.getWorldSeed(), 0x6E616D6564L, keyX, y, keyZ);
        Bound b = choose(offered, Math.max(0, builtins), key);
        if (b == null)
            return false;
        long here = mix(key, chunk.getBlockX(x1), chunk.getBlockZ(z1));
        int turn = new Odds(here).getRandomInt(walls.size());
        for (int i = 0; i < walls.size(); i++) {
            Frame f = new Frame(x1, z1, x2, z2, y, height, walls.get((turn + i) % walls.size()));
            List<Integer> need = b.room().size();
            int nw = need.isEmpty() ? 1 : need.get(0), nd = need.size() > 1 ? need.get(1) : nw;
            if (nw > f.along || nd > f.deep)
                continue;
            if (draw(generator, chunk, b.room(), f, new Odds(mix(here, 2 + i)), keep))
                return true;
        }
        return false;
    }

    /**
     * A house room ({@code house/kitchen}, {@code house/living} ...) inside its walls ({@code x1}..{@code x2} and
     * {@code z1}..{@code z2} are the walls): drawn from a file against the first wall it fits. True when it was.
     */
    public static boolean drawHouseRoom(CityWorldGenerator generator, RealBlocks chunk, String use, int x1, int x2,
            int y, int z1, int z2, int height) {
        int w = x2 - x1 - 1, d = z2 - z1 - 1;
        if (w < 1 || d < 1)
            return false;
        List<Bound> offered = candidates(generator, List.of("house", "house/" + use), Math.max(w, d), Math.max(w, d));
        if (offered.isEmpty())
            return false;
        long key = mix(generator.getWorldSeed(), 0x686F757365L, chunk.getBlockX(x1), y, chunk.getBlockZ(z1));
        Bound b = choose(offered, HOUSE_WEIGHT, key);
        if (b == null)
            return false;
        Odds dice = new Odds(mix(key, 1));
        List<BlockFace> walls = new ArrayList<>(List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST));
        int turn = dice.getRandomInt(4);
        for (int i = 0; i < 4; i++) {
            BlockFace wall = walls.get((turn + i) % 4);
            Frame f = new Frame(x1 + 1, z1 + 1, x2 - 1, z2 - 1, y, height, wall);
            List<Integer> need = b.room().size();
            int nw = need.isEmpty() ? 1 : need.get(0), nd = need.size() > 1 ? need.get(1) : nw;
            if (nw > f.along || nd > f.deep)
                continue;
            if (draw(generator, chunk, b.room(), f, new Odds(mix(key, 2 + i)), (cx, cz) -> false))
                return true;
        }
        return false;
    }

    /**
     * The self-test's: the frame stands every room with its first row against its wall and its first column on the
     * left, and a template turned by {@link Frame#rotation} lands cell for cell where the frame puts it. Null when so.
     */
    public static String checkFrames() {
        for (BlockFace wall : new BlockFace[] { BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST }) {
            Frame f = new Frame(5, 5, 7, 7, 64, 4, wall);
            if (f.inside(f.x(1, 0) + wall.getModX(), f.z(1, 0) + wall.getModZ()))
                return wall + ": the first row is not against the wall";
            BlockFace left = turn(wall, 3);
            if (f.inside(f.x(0, 1) + left.getModX(), f.z(0, 1) + left.getModZ()))
                return wall + ": the first column is not on the left";
            var settings = new StructurePlaceSettings().setRotation(f.rotation());
            int sx = 2, sz = 2, ox = f.x(sx - 1, sz - 1), oz = f.z(sx - 1, sz - 1);
            for (BlockPos c : List.of(new BlockPos(1, 0, 0), new BlockPos(0, 0, 1), new BlockPos(1, 0, 1))) {
                BlockPos rel = StructureTemplate.calculateRelativePosition(settings, c);
                int u = sx - 1 - c.getX(), v = sz - 1 - c.getZ();
                if (rel.getX() != f.x(u, v) - ox || rel.getZ() != f.z(u, v) - oz)
                    return wall + ": a template is turned otherwise than the frame";
            }
        }
        return null;
    }

    // ---- the room's own frame --------------------------------------------------------------------------------

    /** A box of floor (inclusive, chunk-local) seen from inside facing {@code wall}. */
    private static final class Frame {
        final int bx1, bz1, bx2, bz2, y, height, along, deep;
        final BlockFace wall;

        Frame(int bx1, int bz1, int bx2, int bz2, int y, int height, BlockFace wall) {
            this.bx1 = bx1;
            this.bz1 = bz1;
            this.bx2 = bx2;
            this.bz2 = bz2;
            this.y = y;
            this.height = height;
            this.wall = wall;
            boolean ns = wall == BlockFace.NORTH || wall == BlockFace.SOUTH;
            this.along = ns ? bx2 - bx1 + 1 : bz2 - bz1 + 1;
            this.deep = ns ? bz2 - bz1 + 1 : bx2 - bx1 + 1;
        }

        int x(int u, int v) {
            return switch (wall) {
                case SOUTH -> bx2 - u;
                case EAST -> bx2 - v;
                case WEST -> bx1 + v;
                default -> bx1 + u;
            };
        }

        int z(int u, int v) {
            return switch (wall) {
                case SOUTH -> bz2 - v;
                case EAST -> bz1 + u;
                case WEST -> bz2 - u;
                default -> bz1 + v;
            };
        }

        boolean inside(int x, int z) {
            return x >= bx1 && x <= bx2 && z >= bz1 && z <= bz2;
        }

        BlockFace look(String facing) {
            return switch (facing.toLowerCase(java.util.Locale.ROOT)) {
                case "wall" -> wall;
                case "left" -> turn(wall, 3);
                case "right" -> turn(wall, 1);
                default -> wall.getOppositeFace();
            };
        }

        Rotation rotation() {
            // the template's front faces north with its back row against a south wall
            return switch (wall) {
                case NORTH -> Rotation.CLOCKWISE_180;
                case EAST -> Rotation.COUNTERCLOCKWISE_90;
                case WEST -> Rotation.CLOCKWISE_90;
                default -> Rotation.NONE;
            };
        }
    }

    private static BlockFace turn(BlockFace face, int quarters) {
        BlockFace[] round = { BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST };
        for (int i = 0; i < 4; i++)
            if (round[i] == face)
                return round[(i + quarters) % 4];
        return face;
    }

    private static long cellKey(int x, int y, int z) {
        return BlockPos.asLong(x, y, z);
    }

    private record Placed(int x, int y, int z, Material piece, BlockFace facing) {}

    /** Lays the room out first and writes it only if all of it that must stand can. */
    private static boolean draw(CityWorldGenerator generator, RealBlocks chunk, Room room, Frame f, Odds dice,
            BiPredicate<Integer, Integer> keep) {
        Set<Long> taken = new HashSet<>();
        for (List<Integer> c : room.keepClear())
            if (c.size() >= 2 && c.get(0) < f.along && c.get(1) < f.deep)
                for (int dy = 0; dy < 2; dy++)
                    taken.add(cellKey(f.x(c.get(0), c.get(1)), f.y + dy, f.z(c.get(0), c.get(1))));

        // the template first: every filled cell of it must be open and free
        StructureTemplate template = null;
        BlockPos origin = null;
        if (room.template().isPresent()) {
            if (!(chunk.getWorld() instanceof WorldGenRegion region))
                return false;
            var t = SpawnStructures.template(region, room.template().get());
            if (t.isEmpty())
                return false;
            template = t.get();
            var size = template.getSize();
            int sx = size.getX(), sz = size.getZ();
            if (sx > f.along || sz > f.deep || size.getY() >= f.height)
                return false;
            int u0 = (f.along - sx) / 2;
            for (BlockPos cell : SpawnStructures.filledCells(template)) {
                int u = u0 + (sx - 1 - cell.getX()), v = sz - 1 - cell.getZ();
                int x = f.x(u, v), yy = f.y + cell.getY(), z = f.z(u, v);
                if (!open(chunk, x, yy, z, keep, taken, false))
                    return false;
                taken.add(cellKey(x, yy, z));
            }
            origin = new BlockPos(f.x(u0 + sx - 1, sz - 1), f.y, f.z(u0 + sx - 1, sz - 1));
        }

        // then the pieces, each where it can stand among what the room has placed already
        List<Placed> placed = new ArrayList<>();
        for (Piece p : room.pieces()) {
            if (p.chance() < 1 && !dice.playOdds(p.chance()))
                continue;
            int stood = 0;
            for (int n = 0; n < p.count(); n++) {
                Material piece = pieceOf(p, dice);
                if (piece == null)
                    break;
                BlockFace facing = FurnitureTags.facingFor(piece, f.look(p.facing()));
                // (7.6) "at": "ceiling": the piece hangs from the ceiling over any cell of the floor
                boolean hung = p.cell().isEmpty() && "ceiling".equalsIgnoreCase(p.at());
                Placed at = null;
                for (int[] uv : spots(p, f, dice)) {
                    int x = f.x(uv[0], uv[1]), z = f.z(uv[0], uv[1]);
                    int y = hung ? hangAt(chunk, piece, facing, x, z, f) : f.y + (uv.length > 2 ? uv[2] : p.y());
                    if ((hung ? y > f.y && hangs(chunk, piece, facing, x, y, z, f, keep, taken)
                            : fits(chunk, piece, facing, x, y, z, f, keep, taken))
                            && (!p.backed() || backed(chunk, piece, facing, f.look(p.facing()), x, y, z))) {
                        at = new Placed(x, y, z, piece, facing);
                        break;
                    }
                }
                if (at == null)
                    break;
                for (int[] c : chunk.furnitureCells(at.x(), at.y(), at.z(), piece, facing)) {
                    taken.add(cellKey(c[0], c[1], c[2]));
                    // nothing stands under what hangs
                    for (int under = c[1] - 1; hung && under >= f.y; under--)
                        taken.add(cellKey(c[0], under, c[2]));
                }
                placed.add(at);
                stood++;
                if (p.trail().isPresent() && !hung)
                    trail(chunk, p.trail().get(), at, f.look(p.facing()), dice, keep, taken, placed);
            }
            if (stood == 0 && p.required())
                return false;
        }

        if (template != null) {
            var settings = new StructurePlaceSettings().setRotation(f.rotation()).setIgnoreEntities(true)
                    .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
            BlockPos at = new BlockPos(chunk.getBlockX(origin.getX()), origin.getY(), chunk.getBlockZ(origin.getZ()));
            template.placeInWorld((ServerLevelAccessor) chunk.getWorld(), at, at, settings,
                    RandomSource.create(dice.getRandomLong()), Block.UPDATE_CLIENTS);
        }
        for (Placed p : placed)
            chunk.setFurniture(p.x(), p.y(), p.z(), p.piece(), p.facing());
        return true;
    }

    /**
     * 7.6, a piece's {@code trail} ({@link Spawns.Trail}): a line over the floor from the piece, the way it looks
     * or, where that way is shut, the next way round that has room; over the cells kept clear too (it is no
     * obstacle), on whole blocks, never under what is placed already. A cell the piece only holds for its model
     * (a {@code minecraft:light} cell of its layout) is laid too and not counted, so the trail meets the body.
     */
    private static void trail(RealBlocks chunk, Spawns.Trail t, Placed from, BlockFace look, Odds dice,
            BiPredicate<Integer, Integer> keep, Set<Long> taken, List<Placed> placed) {
        Block block = blockOf(t.block()), end = t.end().map(RoomFiles::blockOf).orElse(block);
        if (block == null || end == null || !dice.playOdds(t.odds()))
            return;
        int want = t.max() > t.min() ? t.min() + dice.getRandomInt(t.max() - t.min() + 1) : t.min();
        int[][] foot = chunk.furnitureCells(from.x(), from.y(), from.z(), from.piece(), from.facing());
        int y = from.y();
        Set<Long> own = new HashSet<>(), held = new HashSet<>();
        var parts = me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.furnitureFor(from.piece()).cells();
        for (int[] c : foot)
            y = Math.min(y, c[1]);
        for (int i = 0; i < foot.length; i++) {
            own.add(cellKey(foot[i][0], 0, foot[i][2]));
            if (i < parts.size() && foot[i][1] == y
                    && parts.get(i).block().filter(b -> b == net.minecraft.world.level.block.Blocks.LIGHT).isPresent())
                held.add(cellKey(foot[i][0], 0, foot[i][2]));
        }
        BlockFace way = look;
        for (int turn = 0; turn < 4; turn++, way = clockwise(way)) {
            int x = from.x() + way.getModX(), z = from.z() + way.getModZ();
            List<int[]> cells = new ArrayList<>();
            for (; own.contains(cellKey(x, 0, z)); x += way.getModX(), z += way.getModZ())
                if (held.contains(cellKey(x, 0, z)) && chunk.isSturdyTop(x, y - 1, z))
                    cells.add(new int[] { x, z });
                else
                    cells.clear(); // a part of the piece itself: the trail begins past it
            int under = cells.size();
            for (int k = 0; k < want && open(chunk, x, y, z, keep, taken, true) && chunk.isSturdyTop(x, y - 1, z);
                    k++, x += way.getModX(), z += way.getModZ())
                cells.add(new int[] { x, z });
            if (cells.size() - under < Math.max(1, t.min()))
                continue;
            for (int k = 0; k < cells.size(); k++) {
                Material one = Material.of(k == cells.size() - 1 ? end : block);
                // (its front looks back the way the trail came)
                placed.add(new Placed(cells.get(k)[0], y, cells.get(k)[1], one, FurnitureTags.facingFor(one, way.getOppositeFace())));
                taken.add(cellKey(cells.get(k)[0], y, cells.get(k)[1]));
            }
            return;
        }
    }

    private static BlockFace clockwise(BlockFace face) {
        return switch (face) {
            case NORTH -> BlockFace.EAST;
            case EAST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.WEST;
            default -> BlockFace.NORTH;
        };
    }

    private static Material pieceOf(Piece p, Odds dice) {
        if (p.block().isPresent()) {
            Block b = blockOf(p.block().get());
            return b == null ? null : Material.of(b);
        }
        if (p.pool().isEmpty())
            return null;
        ResourceLocation id = ResourceLocation.tryParse(p.pool().get().startsWith("#") ? p.pool().get().substring(1) : p.pool().get());
        if (id == null)
            return null;
        TagKey<Block> tag = TagKey.create(Registries.BLOCK, id);
        if (MaterialTags.resolve(tag).isEmpty())
            return null;
        return FurnitureTags.pick(tag, dice, 3, 3, 3);
    }

    /** Where a piece may go, in the order to try them: its cell, or every cell of its kind from a random start. */
    private static List<int[]> spots(Piece p, Frame f, Odds dice) {
        List<int[]> out = new ArrayList<>();
        if (p.cell().isPresent()) {
            List<Integer> c = p.cell().get();
            if (c.size() >= 3)
                out.add(new int[] { c.get(0), c.get(2), c.get(1) });
            else if (c.size() == 2)
                out.add(new int[] { c.get(0), c.get(1), p.y() });
            return out;
        }
        String at = p.at().toLowerCase(java.util.Locale.ROOT);
        int midU = (f.along - 1) / 2, midV = (f.deep - 1) / 2;
        for (int u = 0; u < f.along; u++)
            for (int v = 0; v < f.deep; v++) {
                boolean ok = switch (at) {
                    case "wall" -> v == 0;
                    case "front" -> v == f.deep - 1;
                    case "corner" -> v == 0 && (u == 0 || u == f.along - 1);
                    case "side" -> u == 0 || u == f.along - 1;
                    case "middle" -> (u == midU || u == f.along / 2) && (v == midV || v == f.deep / 2);
                    default -> true;
                };
                if (ok)
                    out.add(new int[] { u, v });
            }
        if (out.size() > 1) {
            int start = dice.getRandomInt(out.size());
            List<int[]> turned = new ArrayList<>(out.subList(start, out.size()));
            turned.addAll(out.subList(0, start));
            return turned;
        }
        return out;
    }

    /** Every cell of the piece is open, inside the room and free; its lowest cells stand on something. */
    private static boolean fits(RealBlocks chunk, Material piece, BlockFace facing, int x, int y, int z, Frame f,
            BiPredicate<Integer, Integer> keep, Set<Long> taken) {
        boolean through = me.daddychurchill.CityWorld.Support.Furniture.walkThrough(piece);
        int[][] cells = chunk.furnitureCells(x, y, z, piece, facing);
        Set<Long> own = new HashSet<>();
        for (int[] c : cells)
            own.add(cellKey(c[0], c[1], c[2]));
        for (int[] c : cells) {
            if (!f.inside(c[0], c[2]) || c[1] >= f.y + f.height - 1)
                return false;
            if (!open(chunk, c[0], c[1], c[2], keep, taken, through))
                return false;
            long below = cellKey(c[0], c[1] - 1, c[2]);
            if (!own.contains(below) && !taken.contains(below) && !chunk.isSturdyTop(c[0], c[1] - 1, c[2]))
                return false;
        }
        return true;
    }

    /**
     * 7.6, a piece's {@code backed}: a wall behind every cell of it at its own block's height that has none of its
     * own cells behind it (a bed two cells long has the wall behind its head), {@code look} being the way it looks.
     */
    private static boolean backed(RealBlocks chunk, Material piece, BlockFace facing, BlockFace look, int x, int y, int z) {
        int[][] cells = chunk.furnitureCells(x, y, z, piece, facing);
        Set<Long> own = new HashSet<>();
        for (int[] c : cells)
            own.add(cellKey(c[0], c[1], c[2]));
        for (int[] c : cells) {
            int bx = c[0] - look.getModX(), bz = c[2] - look.getModZ();
            if (c[1] == y && !own.contains(cellKey(bx, y, bz)) && !chunk.isWallBacking(bx, y, bz, look))
                return false;
        }
        return true;
    }

    /**
     * 7.6: where a piece that hangs has its own block over ({@code x}, {@code z}): its highest cell under the first
     * thing over the floor there (the ceiling, whatever the room's height is said to be), or below the floor when
     * there is no ceiling within reach.
     */
    private static int hangAt(RealBlocks chunk, Material piece, BlockFace facing, int x, int z, Frame f) {
        if (x < 0 || x > 15 || z < 0 || z > 15)
            return Integer.MIN_VALUE;
        int ceiling = f.y;
        while (ceiling <= f.y + f.height + 1 && chunk.isEmpty(x, ceiling, z))
            ceiling++;
        if (ceiling > f.y + f.height + 1)
            return Integer.MIN_VALUE;
        int tall = 0;
        for (int[] c : chunk.furnitureCells(x, 0, z, piece, facing))
            tall = Math.max(tall, c[1]);
        return ceiling - 1 - tall;
    }

    /**
     * 7.6: a piece that hangs (somebody's remains on a rope, a lamp): every cell of it open, inside the room and
     * free, something over each of its highest cells to hang from, and nothing under it down to the floor.
     */
    private static boolean hangs(RealBlocks chunk, Material piece, BlockFace facing, int x, int y, int z, Frame f,
            BiPredicate<Integer, Integer> keep, Set<Long> taken) {
        int[][] cells = chunk.furnitureCells(x, y, z, piece, facing);
        Set<Long> own = new HashSet<>();
        for (int[] c : cells)
            own.add(cellKey(c[0], c[1], c[2]));
        for (int[] c : cells) {
            if (!f.inside(c[0], c[2]) || c[1] <= f.y || !open(chunk, c[0], c[1], c[2], keep, taken, false))
                return false;
            if (!own.contains(cellKey(c[0], c[1] + 1, c[2]))
                    && (chunk.isEmpty(c[0], c[1] + 1, c[2]) || taken.contains(cellKey(c[0], c[1] + 1, c[2]))))
                return false;
            for (int under = c[1] - 1; under >= f.y && !own.contains(cellKey(c[0], under, c[2])); under--)
                if (!open(chunk, c[0], under, c[2], keep, taken, false))
                    return false;
        }
        return true;
    }

    private static boolean open(RealBlocks chunk, int x, int y, int z, BiPredicate<Integer, Integer> keep,
            Set<Long> taken, boolean through) {
        if (x < 0 || x > 15 || z < 0 || z > 15 || taken.contains(cellKey(x, y, z)) || !chunk.isEmpty(x, y, z))
            return false;
        return through || !keep.test(x, z) && !chunk.isBesideDoor(x, y, z);
    }
}
