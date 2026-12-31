package me.daddychurchill.CityWorld.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.NeighborhoodContext;
import me.daddychurchill.CityWorld.Context.UrbanContext;
import me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation;
import me.daddychurchill.CityWorld.Support.ContainerLoot;
import me.daddychurchill.CityWorld.Support.Furniture;
import me.daddychurchill.CityWorld.Support.FurnitureTags;
import me.daddychurchill.CityWorld.Support.MaterialTags;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.ShopFitter;
import me.daddychurchill.CityWorld.Support.ShopFloor;
import me.daddychurchill.CityWorld.api.ShopTrade;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * What stands in the arches of a railway viaduct on CityWorld's own land ({@link CountryRailDrawing#arch}): each
 * bay a small unit, as under a city's railway arches. A <b>shop</b> (one of the trades every shop in the world is
 * dealt from, with its counter, stock, wares and keeper, a glazed front and its name over the door), an
 * <b>office</b>, a <b>workshop</b> with a big doorway, a <b>lock-up</b> behind a shutter, or an arch left
 * <b>open</b> as a way through to the other side.
 *
 * <p>Which a bay is comes from the seed and the bay's place on its line alone, by the weights in
 * {@code roads.kinds.railways.arches.units}; a share of them ({@code shuttered}) are shut behind a roller shutter.
 * Outside a town district (farmland, the wild) an arch is open or a lock-up. Every unit that is not open has a door
 * on the footway, a floor, a back wall and a light.
 *
 * <p>The inside is furnished from the kit the rest of the world uses, so what upgrades a shop or a study anywhere
 * upgrades it here: a room file for {@code arch/shop}, {@code arch/office}, {@code arch/workshop} or
 * {@code arch/lockup} ({@link RoomFiles}) is offered first; then a shop is fitted as {@link ShopFitter} fits one
 * (the trade's job block or a shop kind's counter, {@code chests/shop_<trade>}, the wares pools, the till pool, a
 * keeper), an office is {@link Furniture#study}, and the shutter, the doors and the floor are pools
 * ({@code #cityworld:rail/arch_shutter}, {@code fittings/store_door}, {@code fittings/industrial_door},
 * {@code build/planks}). Drawn with the lot ({@code RailLot}), so the lot's own passes follow: decay in a ruined
 * world or zone, overgrowth, a pack's spawn files.
 */
public final class ArchUnits {

    private ArchUnits() {
    }

    /** What a bay holds. */
    public enum Kind {
        SHOP, OFFICE, WORKSHOP, LOCKUP, OPEN;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The column across the chunk of a unit's front (one back from the arch's face) and of its back wall. */
    public static final int FRONT_WALL = CountryRailDrawing.FRONT + 1, BACK_WALL = CountryRailDrawing.BACK;

    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** Whether the district being drawn lets its arches: a town (a neighbourhood or denser), not farmland or the wild. */
    public static boolean lets(PlatMap platmap) {
        return platmap.context instanceof UrbanContext || platmap.context instanceof NeighborhoodContext;
    }

    /**
     * What bay {@code bay} of a line (its blocks along the line divided by {@link CountryRailDrawing#BAY}) holds, by
     * the seed and the settings' weights; {@code town} false: open, or a lock-up one time in three;
     * {@code industrial}: the weights of an industrial district ({@code arches.industrialUnits}: machine shops and
     * storage).
     */
    public static Kind kindOf(CountryRail rail, boolean northSouth, int line, int bay, boolean town, boolean industrial) {
        long roll = rail.roll(northSouth, line, bay, 0x756e6974);
        if (!town)
            return roll % 3 == 0 ? Kind.LOCKUP : Kind.OPEN;
        Map<String, Integer> weights = new TreeMap<>(industrial ? rail.settings().arches().industrialUnits()
                : rail.settings().arches().units());
        int total = 0;
        for (Kind k : Kind.values())
            total += Math.max(0, weights.getOrDefault(k.key(), 0));
        if (total <= 0)
            return Kind.OPEN;
        long at = roll % total;
        for (Kind k : Kind.values()) {
            at -= Math.max(0, weights.getOrDefault(k.key(), 0));
            if (at < 0)
                return k;
        }
        return Kind.OPEN;
    }

    /** Whether the unit of a bay is shut behind its shutter (a lock-up always is). */
    public static boolean shuttered(CountryRail rail, boolean northSouth, int line, int bay, Kind kind) {
        if (kind == Kind.LOCKUP)
            return true;
        if (kind == Kind.OPEN)
            return false;
        return (rail.roll(northSouth, line, bay, 0x73687574) % 1000) < rail.settings().arches().shuttered() * 1000;
    }

    /** The trade of a shop in a bay: one of those the world's shops are dealt from. */
    public static ShopTrade tradeOf(CountryRail rail, boolean northSouth, int line, int bay) {
        List<ShopTrade> trades = new ArrayList<>();
        for (ShopTrade t : ShopTrade.values())
            if (t.available() && t != ShopTrade.POKEMART)
                trades.add(t);
        return trades.get((int) (rail.roll(northSouth, line, bay, 0x74726164) % trades.size()));
    }

    /** One bay in its own terms: {@code m} blocks along the line from the bay's first pier column, {@code c} across. */
    private record Bay(RealBlocks chunk, WorldGenLevel level, boolean ns, int a0, BlockPos.MutableBlockPos cursor) {

        int x(int m, int c) {
            return ns ? c : a0 + m;
        }

        int z(int m, int c) {
            return ns ? a0 + m : c;
        }

        void set(int m, int c, int y, Material material) {
            chunk.setBlock(x(m, c), y, z(m, c), material);
        }

        void set(int m, int c, int y, Material material, BlockFace facing) {
            chunk.setBlock(x(m, c), y, z(m, c), material, facing);
        }

        void state(int m, int c, int y, BlockState state) {
            level.setBlock(cursor.set(chunk.getBlockX(x(m, c)), y, chunk.getBlockZ(z(m, c))), state, 2);
        }

        boolean empty(int m, int c, int y) {
            return chunk.isEmpty(x(m, c), y, z(m, c));
        }

        /** Out of the unit, onto the footway. */
        BlockFace front() {
            return ns ? BlockFace.WEST : BlockFace.NORTH;
        }

        BlockFace back() {
            return ns ? BlockFace.EAST : BlockFace.SOUTH;
        }

        /** Along the line, toward higher {@code m} (1) or lower (-1). */
        BlockFace along(int sign) {
            return ns ? (sign > 0 ? BlockFace.SOUTH : BlockFace.NORTH) : (sign > 0 ? BlockFace.EAST : BlockFace.WEST);
        }
    }

    /** The highest block of air of the arch at {@code m} of a bay (1 to 6) under a bed at {@code bed}. */
    public static int top(int m, int bed) {
        return m == 1 || m == CountryRailDrawing.BAY - 2 ? bed - 4 : m == 2 || m == CountryRailDrawing.BAY - 3 ? bed - 3 : bed - 2;
    }

    /**
     * Fits out the bays of one chunk of viaduct (two of them), once its arches are built and before its rails are
     * laid: writes only inside the arches and on the footway, in this chunk.
     *
     * @param w0     the chunk's first block along the line
     * @param street the streets' level: the footway and a unit's floor are the block above
     * @param bed    the viaduct's bed
     */
    public static void draw(CountryRail rail, CityWorldGenerator generator, RealBlocks real, WorldGenLevel level,
            boolean northSouth, int line, int w0, int street, int bed, CountryRailDrawing.Kit kit) {
        PlatMap platmap = generator.getPlatMap(real.sectionX, real.sectionZ);
        boolean town = lets(platmap);
        boolean industrial = platmap.context instanceof me.daddychurchill.CityWorld.Context.IndustrialContext;
        for (int a0 = 0; a0 < 16; a0 += CountryRailDrawing.BAY) {
            int bay = Math.floorDiv(w0 + a0, CountryRailDrawing.BAY);
            Bay b = new Bay(real, level, northSouth, a0, new BlockPos.MutableBlockPos());
            Kind kind = kindOf(rail, northSouth, line, bay, town, industrial);
            if (kind == Kind.SHOP && !generator.getSettings().includeShops)
                kind = Kind.LOCKUP;
            Odds odds = new Odds(rail.roll(northSouth, line, bay, 0x6f646473));
            lamp(rail, b, kit, bay, street);
            if (kind == Kind.OPEN) {
                // a way through: a lamp under the crown, nothing else
                b.state(3, (FRONT_WALL + BACK_WALL) / 2, bed - 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
                continue;
            }
            boolean shut = shuttered(rail, northSouth, line, bay, kind);
            ShopTrade trade = kind == Kind.SHOP ? tradeOf(rail, northSouth, line, bay) : null;
            shell(b, kit, kind, street, bed, bay);
            front(generator, b, kit, kind, shut, trade, street, bed, odds, bay, industrial);
            furnish(generator, b, kind, trade, street, odds, bay, industrial);
        }
        // a ruin: what the world does to its buildings it does to these (the deck and the track are laid again after)
        if (generator.decaysBuildings()) {
            int x0 = real.getBlockX(0), z0 = real.getBlockZ(0);
            int lo = CountryRailDrawing.FRONT, hi = CountryRailDrawing.BACK;
            generator.destroyWithin(x0 + (northSouth ? lo : 0), x0 + (northSouth ? hi + 1 : 16), street + 2, bed - 2,
                    z0 + (northSouth ? 0 : lo), z0 + (northSouth ? 16 : hi + 1), generator.buildingDecayIntensity());
        }
    }

    /** A lamp on a bracket on the footway side of the pier at the end of a bay, one pier in {@code lampEvery}. */
    private static void lamp(CountryRail rail, Bay b, CountryRailDrawing.Kit kit, int bay, int street) {
        if (Math.floorMod(bay, Math.max(1, rail.settings().arches().lampEvery())) != 0)
            return;
        int c = CountryRailDrawing.FRONT - 1, m = CountryRailDrawing.BAY - 1;
        BlockState bracket = kit.slab().hasProperty(BlockStateProperties.SLAB_TYPE)
                ? kit.slab().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP) : kit.slab();
        b.state(m, c, street + 6, bracket);
        b.state(m, c, street + 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
    }

    private static Material pooled(net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> tag, long roll, Material fallback) {
        List<Material> pool = MaterialTags.resolve(tag);
        return pool.isEmpty() ? fallback : pool.get((int) Math.floorMod(roll, (long) pool.size()));
    }

    /** The floor, the back wall (with a high window for a shop or an office) and the lights. */
    private static void shell(Bay b, CountryRailDrawing.Kit kit, Kind kind, int street, int bed, int bay) {
        Material brick = Material.of(kit.brick().getBlock());
        Material floor = kind == Kind.SHOP || kind == Kind.OFFICE
                ? pooled(MaterialTags.BUILD_PLANKS, bay * 31L + 7, Material.SPRUCE_PLANKS) : null;
        for (int m = 1; m <= CountryRailDrawing.BAY - 2; m++) {
            if (floor != null)
                for (int c = FRONT_WALL + 1; c < BACK_WALL; c++)
                    b.set(m, c, street + 1, floor);
            for (int y = street + 2; y <= top(m, bed); y++)
                b.set(m, BACK_WALL, y, (kind == Kind.SHOP || kind == Kind.OFFICE) && (m == 3 || m == 4) && y == street + 4
                        ? Material.GLASS : brick);
            // where the front and the back wall meet the arch's shoulder the vault has an upturned stair, which leaves a
            // quarter of its cell open over the wall: whole brick there, so each wall closes against the arch
            if (top(m, bed) < bed - 2) {
                b.set(m, BACK_WALL, top(m, bed) + 1, brick);
                b.set(m, FRONT_WALL, top(m, bed) + 1, brick);
            }
        }
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        b.state(3, FRONT_WALL + 2, bed - 2, lantern);
        b.state(4, BACK_WALL - 2, bed - 2, lantern);
    }

    /**
     * The unit's front, one block back from the arch's face: a glazed shopfront with its door and a coloured board
     * over it, an office's windows over a brick sill, a workshop open from pier to pier under its rolled shutter, a
     * lock-up's shutter with a small door beside it. {@code shut}: the glazing and the doorway are behind the
     * shutter, and the door is all that opens.
     * <p>One rule for every kind: a unit with a door has a whole front, wall, glass or shutter from the floor to the
     * arch; an open front (a workshop that is not shut) has no door and no strip of wall, only the roll over it.
     */
    private static void front(CityWorldGenerator generator, Bay b, CountryRailDrawing.Kit kit, Kind kind, boolean shut,
            ShopTrade trade, int street, int bed, Odds odds, int bay, boolean industrial) {
        Material brick = Material.of(kit.brick().getBlock());
        Material shutter = pooled(MaterialTags.RAIL_ARCH_SHUTTER, bay * 13L + 5, Material.BLUE_TERRACOTTA);
        Material board = pooled(MaterialTags.BUILD_TERRACOTTA, bay * 17L + 3, Material.BLUE_TERRACOTTA);
        int c = FRONT_WALL, sill = street + 2, head = street + 4, last = CountryRailDrawing.BAY - 2;
        boolean openFront = kind == Kind.WORKSHOP && !shut;
        int doorAt = openFront ? -1 : kind == Kind.SHOP || kind == Kind.OFFICE ? 3 : kind == Kind.WORKSHOP ? 1 : last;
        for (int m = 1; m <= last; m++) {
            int top = top(m, bed);
            for (int y = sill; y <= top; y++) {
                if (m == doorAt && y <= sill + 1)
                    continue; // the door, below
                Material here;
                if (y > head)
                    here = kind == Kind.SHOP ? board : kind == Kind.OFFICE ? brick : shutter; // over the opening
                else if (kind == Kind.SHOP)
                    here = shut ? shutter : Material.GLASS;
                else if (kind == Kind.OFFICE)
                    here = m == 1 || m == last || y == sill ? brick : shut ? shutter : Material.GLASS;
                else if (kind == Kind.WORKSHOP)
                    here = openFront ? null : m == doorAt ? brick : shutter;
                else
                    here = m == doorAt ? brick : shutter;
                if (here == null)
                    b.state(m, c, y, AIR); // a workshop's doorway, open
                else
                    b.set(m, c, y, here);
            }
        }
        Material door = kind == Kind.SHOP || kind == Kind.OFFICE
                ? pooled(MaterialTags.FITTINGS_STORE_DOOR, bay * 7L + 1, Material.BIRCH_DOOR)
                : pooled(MaterialTags.FITTINGS_INDUSTRIAL_DOOR, bay * 7L + 1, Material.SPRUCE_DOOR);
        if (doorAt >= 0)
            b.chunk().setDoor(b.x(doorAt, c), sill, b.z(doorAt, c), door, b.front());
        // its name, or the arch's number, on a sign over the footway
        String[] name = kind == Kind.SHOP && trade != null
                ? generator.odonymProvider.generateShopName(generator, odds, trade.displayName())
                : new String[] { "Arch " + Math.floorMod(bay, 1000),
                        kind == Kind.OFFICE ? "Office" : kind == Kind.WORKSHOP ? industrial ? "Machine shop" : "Workshop"
                                : industrial ? "Storage" : "", "", "" };
        int signAt = kind == Kind.SHOP || kind == Kind.OFFICE ? 4 : 3;
        if (top(signAt, bed) >= head + 1 && b.empty(signAt, c - 1, head + 1))
            b.chunk().setWallSign(b.x(signAt, c - 1), head + 1, b.z(signAt, c - 1), Material.OAK_WALL_SIGN, b.front(), name);
    }

    /** The inside: a room file's where a pack offers one for this kind of arch, else the world's own kit. */
    private static void furnish(CityWorldGenerator generator, Bay b, Kind kind, ShopTrade trade, int street, Odds odds, int bay,
            boolean industrial) {
        RealBlocks chunk = b.chunk();
        int y = street + 2, m1 = 1, m2 = CountryRailDrawing.BAY - 2, c1 = FRONT_WALL + 1, c2 = BACK_WALL - 1;
        int x1 = Math.min(b.x(m1, c1), b.x(m2, c2)), x2 = Math.max(b.x(m1, c1), b.x(m2, c2));
        int z1 = Math.min(b.z(m1, c1), b.z(m2, c2)), z2 = Math.max(b.z(m1, c1), b.z(m2, c2));
        // (an industrial district's machine shop or store takes a room file of its own name first, where a pack has one)
        List<String> uses = industrial && kind == Kind.WORKSHOP ? List.of("arch/machine_shop", "arch/workshop")
                : industrial && kind == Kind.LOCKUP ? List.of("arch/storage", "arch/lockup") : List.of("arch/" + kind.key());
        boolean filed = RoomFiles.drawNamedRoom(generator, chunk, uses, 3, x1, x2, y, z1, z2, 3,
                List.of(b.back(), b.along(1), b.along(-1)), chunk.getBlockX(x1), chunk.getBlockZ(z1), (x, z) -> false);
        if (filed && kind != Kind.SHOP)
            return;
        int back = c2; // the row against the back wall
        if (kind == Kind.SHOP) {
            var kindOf = ShopKinds.pick(generator, trade, chunk.getBlockX(x1) >> 2, chunk.getBlockZ(z1) >> 2);
            ShopKinds.Kind shop = kindOf == null ? null : kindOf.kind();
            Material counter = ShopFitter.jobBlockFor(trade);
            if (shop != null && shop.counter().isPresent()) {
                List<Material> counters = ShopKinds.Kind.blocks(shop.counter().get());
                if (!counters.isEmpty())
                    counter = counters.get(Math.floorMod(bay, counters.size()));
            }
            if (counter == null)
                return;
            // the counter against the back wall facing the door, the keeper and a mat before it, stock beside it
            if (b.empty(4, back, y)) {
                b.set(4, back, y, counter, b.front());
                Material mat = ShopFitter.matFor(trade);
                if (mat != null && b.empty(4, back - 1, y))
                    b.set(4, back - 1, y, mat);
                generator.spawnProvider.spawnWorker(generator, chunk, odds, b.x(4, back - 1), y, b.z(4, back - 1),
                        shop != null ? shop.professionId(trade) : trade.profession());
                List<Material> tills = ShopFitter.tills();
                if (!tills.isEmpty() && chunk.isEmpty(b.x(4, back), y + 1, b.z(4, back))) {
                    Material till = tills.get(Math.floorMod(bay, tills.size()));
                    chunk.setFurniture(b.x(4, back), y + 1, b.z(4, back), till, FurnitureTags.facingFor(till, b.front()));
                }
            }
            if (b.empty(3, back, y)) {
                chunk.setChest(generator, b.x(3, back), y, b.z(3, back), b.front(), odds, generator.lootProvider,
                        LootLocation.SHOP, Material.BARREL);
                ContainerLoot.restockAt(chunk, b.x(3, back), y, b.z(3, back), shop != null && shop.loot().isPresent()
                        ? shop.loot().get()
                        : "cityworld:chests/shop_" + trade.name().toLowerCase(Locale.ROOT), odds);
            }
            if (filed)
                return;
            // the trade's wares along the side walls where a pack fills the pools, else shelves
            List<Material> wares = new ArrayList<>();
            if (shop != null)
                for (String named : shop.wares())
                    wares.addAll(ShopKinds.Kind.blocks(named));
            if (wares.isEmpty())
                wares.addAll(ShopFitter.tradeWares(trade));
            Material shelf = Furniture.shelfMaterial(generator, odds);
            int n = 0;
            for (int c = c1 + 1; c < back; c++)
                for (int side = 0; side < 2; side++) {
                    int m = side == 0 ? m1 : m2;
                    if ((c + side) % 2 != 0 || !b.empty(m, c, y))
                        continue;
                    BlockFace into = b.along(side == 0 ? 1 : -1);
                    if (!wares.isEmpty()) {
                        Material rack = wares.get(Math.floorMod(bay * 31 + n++, wares.size()));
                        chunk.setFurniture(b.x(m, c), y, b.z(m, c), rack, FurnitureTags.facingFor(rack, into));
                        // (8.2) one that fills its block carries a second, as in any shop
                        if (generator.flatWalls && ShopFloor.stacks(rack) && !b.empty(m, c, y) && b.empty(m, c, y + 1))
                            chunk.setFurniture(b.x(m, c), y + 1, b.z(m, c), rack, FurnitureTags.facingFor(rack, into));
                    } else if (shelf != null) {
                        b.set(m, c, y, shelf, into);
                        if (b.empty(m, c, y + 1))
                            b.set(m, c, y + 1, shelf, into);
                    }
                }
            if (trade == ShopTrade.GREENGROCER) {
                List<Material> produce = MaterialTags.resolve(MaterialTags.FARM_PRODUCE);
                if (!produce.isEmpty() && b.empty(5, back, y))
                    b.set(5, back, y, produce.get(odds.getRandomInt(produce.size())));
            }
        } else if (kind == Kind.OFFICE) {
            // (a study's walls are the cells round its floor)
            Furniture.study(generator, chunk, odds, x1 - 1, x2 + 1, y, z1 - 1, z2 + 1);
            Furniture.wallDecor(generator, chunk, odds, x1 - 1, x2 + 1, y, z1 - 1, z2 + 1);
            if (b.empty(m2, back, y))
                Furniture.pottedPlant(chunk, odds, b.x(m2, back), y, b.z(m2, back));
            if (b.empty(m1, back, y))
                Furniture.floorLamp(chunk, odds, b.x(m1, back), y, b.z(m1, back));
        } else if (kind == Kind.WORKSHOP) {
            Material[] bench = { Material.CRAFTING_TABLE, Material.SMITHING_TABLE, Material.STONECUTTER, Material.ANVIL };
            // a machine shop: its machines from their pool (a mod's lathes and presses come in through the tag), along
            // the back wall and down one side, with a stack of metal by the door
            List<Material> machines = industrial ? MaterialTags.resolve(MaterialTags.RAIL_ARCH_MACHINE) : List.of();
            for (int k = 0; k < bench.length; k++)
                if (b.empty(2 + k, back, y))
                    b.set(2 + k, back, y, machines.isEmpty() ? bench[(k + Math.floorMod(bay, bench.length)) % bench.length]
                            : machines.get(Math.floorMod(bay * 3 + k, machines.size())), b.front());
            if (!machines.isEmpty()) {
                for (int k = 0; k < 2; k++)
                    if (b.empty(m2, back - 1 - k, y))
                        b.set(m2, back - 1 - k, y, machines.get(Math.floorMod(bay * 5 + 4 + k, machines.size())), b.front());
                if (b.empty(m2, c1, y))
                    b.set(m2, c1, y, (bay & 1) == 0 ? Material.IRON_BLOCK : Material.COPPER_BLOCK);
            }
            if (b.empty(m2, back, y))
                chunk.setChest(generator, b.x(m2, back), y, b.z(m2, back), b.front(), odds, generator.lootProvider,
                        (bay & 1) == 0 ? LootLocation.WOODWORKS : LootLocation.STONEWORKS, Material.BARREL);
            if (b.empty(m1, back, y))
                b.set(m1, back, y, Material.CAULDRON);
        } else {
            // a lock-up: what somebody keeps in it
            for (int k = 0; k < 4; k++) {
                int m = k < 2 ? m1 + k : m2 - (k - 2), c = back - (k % 2);
                if (!b.empty(m, c, y))
                    continue;
                chunk.setChest(generator, b.x(m, c), y, b.z(m, c), b.front(), odds, generator.lootProvider,
                        LootLocation.STORAGE_SHED, k == 0 ? Material.CHEST : Material.BARREL);
                if (k % 2 == 1 && b.empty(m, c, y + 1))
                    b.set(m, c, y + 1, Material.BARREL);
            }
        }
    }
}
