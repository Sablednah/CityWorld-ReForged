package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.api.ShopTrade;
import me.daddychurchill.CityWorld.api.ShopType;
import me.daddychurchill.CityWorld.Plugins.LootProvider;

/**
 * Drops a villager job-site block on a classified shop's ground floor, so a store <em>reads</em> as its
 * trade (a cartography table = the map seller, a fletching table = the fletcher) and a villager can
 * claim the profession. MODERN dressing, gated by the {@code shops} setting; runs as a post-decoration
 * pass like {@link Overgrowth}, after the lot's own interior is drawn, so it lands in genuinely open
 * floor rather than fighting the room populator.
 *
 * <p>Placement is guaranteed-but-tidy: it scans the ground-floor interior for open cells standing on a
 * solid floor, prefers one against a wall or shelf (so the counter reads as "placed", not marooned),
 * faces the block inward, and lays a trade-coloured mat in front. One counter per chunk of the shop —
 * a multi-chunk store simply gets a few. All writes stay in-chunk.
 */
public final class ShopFitter {

    private ShopFitter() {}

    public static void apply(CityWorldGenerator generator, PlatLot lot, RealBlocks chunk, Odds odds) {
        ShopType shop = lot.getShopType();
        if (shop == null)
            return;
        // a kind of shop from data (cityworld:shop_kind, 7.4): this trade under another name, with its own counter,
        // mat, wares, stock and keeper where its file names them; null for the plain trade
        me.daddychurchill.CityWorld.worldgen.ShopKinds.Entry kindOf = me.daddychurchill.CityWorld.worldgen.ShopKinds
                .pick(generator, shop.trade(), chunk.sectionX, chunk.sectionZ);
        me.daddychurchill.CityWorld.worldgen.ShopKinds.Kind kind = kindOf == null ? null : kindOf.kind();
        Material jobBlock = jobBlockFor(shop.trade());
        if (kind != null && kind.counter().isPresent()) {
            List<Material> counters = me.daddychurchill.CityWorld.worldgen.ShopKinds.Kind.blocks(kind.counter().get());
            if (!counters.isEmpty())
                jobBlock = counters.get(Math.floorMod(chunk.sectionX * 31 + chunk.sectionZ, counters.size()));
        }
        if (jobBlock == null)
            return;

        // Find the ground-floor interior cells (open, standing on a solid floor), splitting those that
        // back onto something solid from those in the open — we prefer the former.
        List<int[]> againstWall = new ArrayList<>();
        List<int[]> inTheOpen = new ArrayList<>();
        for (int x = 3; x <= 12; x++) {
            for (int z = 3; z <= 12; z++) {
                int fy = floorY(chunk, x, z, generator.streetLevel);
                if (fy < 0)
                    continue;
                if (solid(chunk, x + 1, fy, z) || solid(chunk, x - 1, fy, z)
                        || solid(chunk, x, fy, z + 1) || solid(chunk, x, fy, z - 1))
                    againstWall.add(new int[] { x, fy, z });
                else
                    inTheOpen.add(new int[] { x, fy, z });
            }
        }
        List<int[]> spots = !againstWall.isEmpty() ? againstWall : inTheOpen;
        if (spots.isEmpty())
            return;

        int[] c = spots.get(odds.getRandomInt(spots.size()));
        int x = c[0], y = c[1], z = c[2];

        // Face the counter inward (toward the room's middle), so it presents to a customer.
        BlockFace facing = inward(x, z);
        // 8.2: a planned shop has its counter already, a cell of it kept for the trade's block (Support/ShopPlan);
        // its tills, racks and stock stand where the plan has them. (A ruin may have lost it: then as ever.)
        int[] planned = plannedCounter(lot, chunk);
        if (planned != null) {
            x = planned[0];
            y = planned[1];
            z = planned[2];
            facing = COUNTER_SIDES[planned[3]];
        }
        chunk.setBlock(x, y, z, jobBlock, facing);

        // A trade-coloured mat in front of the counter, where a shopper would stand.
        Material mat = matFor(shop.trade());
        if (kind != null && kind.mat().isPresent()) {
            List<Material> mats = me.daddychurchill.CityWorld.worldgen.ShopKinds.Kind.blocks(kind.mat().get());
            if (!mats.isEmpty())
                mat = mats.get(0);
        }
        int fx = x + facing.getModX(), fz = z + facing.getModZ();
        if (mat != null && inChunk(fx, fz) && chunk.isEmpty(fx, y, fz) && solid(chunk, fx, y - 1, fz))
            chunk.setBlock(fx, y, fz, mat);

        // and the shopkeeper — an employed villager of the trade, tending the counter
        int wx = inChunk(fx, fz) ? fx : x, wz = inChunk(fx, fz) ? fz : z;
        if (planned != null && inChunk(x - facing.getModX(), z - facing.getModZ())
                && chunk.isEmpty(x - facing.getModX(), y, z - facing.getModZ())) {
            wx = x - facing.getModX(); // behind it
            wz = z - facing.getModZ();
        }
        generator.spawnProvider.spawnWorker(generator, chunk, odds, wx, y, wz,
                kind != null ? kind.professionId(shop.trade()) : shop.trade().profession());

        // storage/wares flanking the counter (both perpendicular sides): a barrel one side, and a
        // decorated pot or a second barrel the other, so it reads as a stocked counter
        int sx = x - facing.getModZ(), sz = z + facing.getModX();
        if (planned == null && inChunk(sx, sz) && chunk.isEmpty(sx, y, sz) && solid(chunk, sx, y - 1, sz)) {
            chunk.setChest(generator, sx, y, sz, facing, odds, generator.lootProvider,
                    LootProvider.LootLocation.SHOP, Material.BARREL);
            // the trade's own stock (chests/shop_<trade>); the generic shop table stays if a pack removed it
            ContainerLoot.restockAt(chunk, sx, y, sz, kind != null && kind.loot().isPresent() ? kind.loot().get()
                    : shop.stockTable(), odds);
        }
        int sx2 = x + facing.getModZ(), sz2 = z - facing.getModX();
        if (planned == null && inChunk(sx2, sz2) && chunk.isEmpty(sx2, y, sz2) && solid(chunk, sx2, y - 1, sz2)) {
            Material ware = odds.flipCoin() ? Material.DECORATED_POT : Material.BARREL;
            // a greengrocer shows a crate of produce when a mod supplies them (#cityworld:farm/produce)
            java.util.List<Material> produce = shop.trade() == me.daddychurchill.CityWorld.api.ShopTrade.GREENGROCER
                    ? MaterialTags.resolve(MaterialTags.FARM_PRODUCE) : java.util.List.of();
            // a kind's own wares (a rack, a crate, a machine), faced as the counter is
            List<Material> wares = new ArrayList<>();
            if (kind != null)
                for (String name : kind.wares())
                    wares.addAll(me.daddychurchill.CityWorld.worldgen.ShopKinds.Kind.blocks(name));
            // or the trade's own, from a pool (#cityworld:shop/<trade>/wares; empty as shipped)
            if (wares.isEmpty())
                wares.addAll(tradeWares(shop.trade()));
            if (!wares.isEmpty()) {
                // a pooled piece is turned by its facingOffset (setFurniture does not: Yuushya's racks faced the wall)
                Material shown = wares.get(Math.floorMod(chunk.sectionX * 17 + chunk.sectionZ * 5, wares.size()));
                chunk.setBlock(sx2, y, sz2, shown, FurnitureTags.facingFor(shown, facing));
            }
            else if (!produce.isEmpty())
                chunk.setBlock(sx2, y, sz2, produce.get(odds.getRandomInt(produce.size())));
            else
                chunk.setBlock(sx2, y, sz2, ware, facing);
        }

        // More of the trade's wares along the walls, and a till on the counter, where a pack fills the pools
        // (#cityworld:shop/<trade>/wares, #cityworld:shop/wares, #cityworld:shop/till: all empty as shipped, and
        // then nothing here is drawn and no roll is made). A rack stands with its back to a wall, never by a door
        // or in front of the counter; which rack is by its place, so the lot's dice are not touched.
        List<Material> racks = tradeWares(shop.trade());
        if (!racks.isEmpty() && planned == null) {
            int stood = 0;
            for (int[] spot : againstWall) {
                if (stood >= RACKS)
                    break;
                int rx = spot[0], ry = spot[1], rz = spot[2];
                // one cell in three, so a wall is not solid racks; and not the counter's own cells
                if (Math.floorMod(rx * 7 + rz * 13 + chunk.sectionX + chunk.sectionZ, 3) != 0
                        || Math.abs(rx - x) + Math.abs(rz - z) <= 1 || (rx == fx && rz == fz) || !chunk.isEmpty(rx, ry, rz)
                        || !chunk.isEmpty(rx, ry + 1, rz))
                    continue;
                BlockFace back = wallBehind(chunk, rx, ry, rz);
                if (back == null || isDoor(chunk, rx + 1, ry, rz) || isDoor(chunk, rx - 1, ry, rz)
                        || isDoor(chunk, rx, ry, rz + 1) || isDoor(chunk, rx, ry, rz - 1))
                    continue;
                Material rack = racks.get(Math.floorMod(rx * 31 + rz * 17 + chunk.sectionX * 5 + chunk.sectionZ * 3, racks.size()));
                if (chunk.setFurniture(rx, ry, rz, rack, FurnitureTags.facingFor(rack, back.getOppositeFace()))) {
                    stood++;
                    if (generator.flatWalls && ShopFloor.stacks(rack) && chunk.isEmpty(rx, ry + 1, rz)) // (8.2)
                        chunk.setFurniture(rx, ry + 1, rz, rack, FurnitureTags.facingFor(rack, back.getOppositeFace()));
                }
            }
        }
        // 7.4: what a trade hangs on its walls at head height (#cityworld:shop/<trade>/wall: clothes on hooks in a
        // draper's; empty as shipped, and then nothing is looked for), over bare floor, never by a door; which piece
        // and where by place, so the lot's dice are not touched
        List<Material> hung = MaterialTags.resolve(TRADE_WALL.get(shop.trade()));
        if (!hung.isEmpty()) {
            int count = 0;
            for (int[] spot : againstWall) {
                if (count >= WALL_PIECES)
                    break;
                int hx = spot[0], hy = spot[1], hz = spot[2];
                if (Math.floorMod(hx * 5 + hz * 11 + chunk.sectionX * 3 + chunk.sectionZ, 2) != 0
                        || !chunk.isEmpty(hx, hy, hz) || isDoor(chunk, hx + 1, hy, hz) || isDoor(chunk, hx - 1, hy, hz)
                        || isDoor(chunk, hx, hy, hz + 1) || isDoor(chunk, hx, hy, hz - 1))
                    continue;
                Material piece = hung.get(Math.floorMod(hx * 13 + hz * 7 + chunk.sectionX + chunk.sectionZ * 5, hung.size()));
                if (Furniture.hangOnWall(chunk, hx, hy + 1, hz, piece))
                    count++;
            }
        }
        List<Material> tills = MaterialTags.resolve(SHOP_TILL);
        if (planned == null && !tills.isEmpty() && solid(chunk, x, y, z) && chunk.isEmpty(x, y + 1, z)) {
            Material till = tills.get(Math.floorMod(chunk.sectionX * 3 + chunk.sectionZ * 7, tills.size()));
            chunk.setFurniture(x, y + 1, z, till, FurnitureTags.facingFor(till, facing));
        }

        // the shop's name (one name, used on both signs)
        String[] name = generator.odonymProvider.generateShopName(generator, odds,
                kind != null ? kind.name() : shop.trade().displayName());
        if (BuildingSigns.enabled(generator)) { // the name on its big sign (8.2); the one above is drawn all the same
            String[] own = BuildingNames.hanging(generator, chunk.sectionX, chunk.sectionZ);
            if (own != null)
                name = own;
        }

        // The sign board: oak, or — for half the shops, when a mod supplies them — a painted one from
        // #cityworld:fittings/shop_sign (Farmer's Delight's canvas signs), the same colour inside and out.
        Material hanging = Material.OAK_HANGING_SIGN, wallHanging = Material.OAK_WALL_HANGING_SIGN;
        java.util.List<Material> painted = MaterialTags.resolve(MaterialTags.FITTINGS_SHOP_SIGN);
        if (!painted.isEmpty() && odds.flipCoin()) {
            Material board = painted.get(odds.getRandomInt(painted.size()));
            Material onWall = MaterialTags.wallHangingSign(board);
            if (onWall != null) {
                hanging = board;
                wallHanging = onWall;
            }
        }

        // an interior hanging sign over the counter, hung from the ceiling
        if (chunk.isEmpty(x, y + 1, z) && chunk.isEmpty(x, y + 2, z) && solid(chunk, x, y + 3, z))
            chunk.setSignPost(x, y + 2, z, hanging, facing, name);

        // and, if the shop has a front door, a hanging shopfront sign outside above it
        exteriorSign(chunk, y, wallHanging, name);

        // now and then a cash machine, when a mod supplies one (Support/Atms)
        Atms.place(generator, chunk, odds, generator.getSettings().oddsOfAtmInShops,
                (ax, az) -> floorY(chunk, ax, az, generator.streetLevel),
                (ax, az) -> planned != null && !((PlannedShop) lot).shopFloor().spare(ax, az));
    }

    private static final BlockFace[] COUNTER_SIDES = { BlockFace.NORTH, BlockFace.SOUTH, BlockFace.WEST, BlockFace.EAST };

    /** The cell a planned shop keeps for its trade's block, {x, y, z, side}; null without a plan or the counter. */
    private static int[] plannedCounter(PlatLot lot, RealBlocks chunk) {
        if (!(lot instanceof PlannedShop building) || building.shopFloor() == null)
            return null;
        for (FloorGrid.Item it : building.shopFloor().items)
            if (it.what() == FloorGrid.What.JOB && solid(chunk, it.x(), building.shopFloorAt(), it.z())
                    && solid(chunk, it.x(), building.shopFloorAt() - 1, it.z()))
                return new int[] { it.x(), building.shopFloorAt(), it.z(), it.side() };
        return null;
    }

    /**
     * Hang a shopfront sign on the outside wall just above a ground-floor door. The door is taken to face
     * the street (perimeter doors point away from the building centre), and the sign attaches to the wall
     * above it, facing out. First door that yields a clear spot wins; skips quietly if none does.
     */
    private static void exteriorSign(RealBlocks chunk, int y, Material board, String[] name) {
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
                if (!isDoor(chunk, x, y, z))
                    continue;
                BlockFace out = outward(x, z);
                int ox = x + out.getModX(), oz = z + out.getModZ();
                if (inChunk(ox, oz) && solid(chunk, x, y + 2, z)
                        && chunk.isEmpty(ox, y + 1, oz) && chunk.isEmpty(ox, y + 2, oz)) {
                    // a wall hanging sign's bar runs ALONG its facing axis and pins into the wall at its end,
                    // so the facing must be across the wall's outward direction: the board then hangs out
                    // over the door like a pub sign. Facing outward left the bar floating in the air and the
                    // board flat against nothing (owner, 2026-09-18: "need rotating 90 deg").
                    chunk.setWallSign(ox, y + 2, oz, board,
                            BlockFace.fromDirection(out.toDirection().getClockWise()), name);
                    return;
                }
            }
    }

    /** Any DoorBlock — the shop fronts come from a pool now, and a fixed list of six wood doors lost every
     *  shop its sign the day Macaw's doors arrived (owner, 2026-09-18). */
    /** How many racks of wares a shop's chunk takes along its walls, at most. */
    private static final int RACKS = 4;
    /** What stands on a shop's counter: {@code #cityworld:shop/till} (a till, a card reader). Empty as shipped. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> SHOP_TILL = MaterialTags
            .key("cityworld:shop/till");
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> SHOP_WARES = MaterialTags
            .key("cityworld:shop/wares");
    private static final java.util.Map<ShopTrade, net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block>> TRADE_WARES = new java.util.EnumMap<>(
            ShopTrade.class);
    private static final java.util.Map<ShopTrade, net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block>> TRADE_WALL = new java.util.EnumMap<>(
            ShopTrade.class);
    static {
        for (ShopTrade trade : ShopTrade.values()) {
            String name = trade.name().toLowerCase(java.util.Locale.ROOT);
            TRADE_WARES.put(trade, MaterialTags.key("cityworld:shop/" + name + "/wares"));
            TRADE_WALL.put(trade, MaterialTags.key("cityworld:shop/" + name + "/wall"));
        }
    }

    /** How many of a trade's wall pieces a shop's chunk hangs, at most. */
    private static final int WALL_PIECES = 4;

    /**
     * What a trade sells, as blocks to stand in its shop: {@code #cityworld:shop/<trade>/wares} (the trade's
     * name in lower case: {@code bookshop}, {@code newsagent}, {@code greengrocer}...), and where that is empty
     * {@code #cityworld:shop/wares}, which any shop takes. Both ship empty: a mod with shop fittings fills them
     * (Yuushya Townscape's goods shelves, 7.4).
     */
    public static List<Material> tradeWares(ShopTrade trade) {
        List<Material> own = MaterialTags.resolve(TRADE_WARES.get(trade));
        return own.isEmpty() ? MaterialTags.resolve(SHOP_WARES) : own;
    }

    /** The side of a cell that has a wall behind it, floor to head: null where none has. */
    private static BlockFace wallBehind(RealBlocks chunk, int x, int y, int z) {
        for (BlockFace side : new BlockFace[] { BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST }) {
            int wx = x + side.getModX(), wz = z + side.getModZ();
            if (solid(chunk, wx, y, wz) && solid(chunk, wx, y + 1, wz) && !isDoor(chunk, wx, y, wz))
                return side;
        }
        return null;
    }

    private static boolean isDoor(RealBlocks chunk, int x, int y, int z) {
        return chunk.isDoor(x, y, z);
    }

    /** The dominant horizontal direction from (x,z) away from the chunk centre — a perimeter door's street side. */
    private static BlockFace outward(int x, int z) {
        int dx = x - 8, dz = z - 8;
        if (Math.abs(dx) >= Math.abs(dz))
            return dx >= 0 ? BlockFace.EAST : BlockFace.WEST;
        return dz >= 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    /** Lowest floor of the ground storey at (x,z): open here and above, solid underfoot. -1 if none. */
    private static int floorY(RealBlocks chunk, int x, int z, int streetLevel) {
        for (int y = streetLevel + 1; y < streetLevel + 4; y++)
            if (chunk.isEmpty(x, y, z) && chunk.isEmpty(x, y + 1, z) && !chunk.isEmpty(x, y - 1, z))
                return roofed(chunk, x, y, z) ? y : -1;
        return -1;
    }

    /**
     * Whether a floor cell is indoors (7.4): under a roof, and walled in, any of the four ways along the floor
     * meeting a wall before it comes out from under the roof (within sixteen cells; further is taken as indoors). A
     * rounded corner's porch is floor inside the building's lines with the sky over it, and a ledge the floor above juts
     * out over has a roof and no wall: racks of wares, and once the counter, stood in both out of doors (the owner's
     * 1.21.1 looks, 2026-12-06 and 07).
     */
    private static boolean roofed(RealBlocks chunk, int x, int y, int z) {
        if (!under(chunk, x, y, z))
            return false;
        for (int[] way : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            for (int k = 1; k <= 16; k++) {
                int wx = x + way[0] * k, wz = z + way[1] * k;
                if (!chunk.isEmpty(wx, y, wz) || !chunk.isEmpty(wx, y + 1, wz))
                    break;
                if (!under(chunk, wx, y, wz))
                    return false;
            }
        return true;
    }

    /** Something with a whole underside within the storey over a floor cell. */
    private static boolean under(RealBlocks chunk, int x, int y, int z) {
        for (int up = y + 2; up <= y + 12; up++)
            if (chunk.isSturdyBottom(x, up, z))
                return true;
        return false;
    }

    private static boolean solid(RealBlocks chunk, int x, int y, int z) {
        return inChunk(x, z) && !chunk.isEmpty(x, y, z);
    }

    private static boolean inChunk(int x, int z) {
        return x >= 0 && x < 16 && z >= 0 && z < 16;
    }

    /** The dominant horizontal direction from (x,z) toward the chunk centre (8,8). */
    private static BlockFace inward(int x, int z) {
        int dx = 8 - x, dz = 8 - z;
        if (Math.abs(dx) >= Math.abs(dz))
            return dx >= 0 ? BlockFace.EAST : BlockFace.WEST;
        return dz >= 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    /** The vanilla job-site block that marks each trade (all present in {@code Material}). */
    public static Material jobBlockFor(ShopTrade trade) {
        return switch (trade) {
            case NEWSAGENT, BOOKSHOP -> Material.LECTERN;
            case GREENGROCER -> Material.COMPOSTER;
            case FISHMONGER -> Material.BARREL;
            case BUTCHER -> Material.SMOKER;
            case APOTHECARY -> Material.BREWING_STAND;
            case CARTOGRAPHER -> Material.CARTOGRAPHY_TABLE;
            case FLETCHER -> Material.FLETCHING_TABLE;
            case BUILDERS_MERCHANT -> Material.STONECUTTER;
            case ARMOURER -> Material.BLAST_FURNACE;
            case TOOLSMITH -> Material.SMITHING_TABLE;
            case WEAPONSMITH -> Material.GRINDSTONE;
            case COBBLER -> Material.CAULDRON;
            case DRAPER -> Material.LOOM;
            // the PC is two high through its furniture layout; the plain setBlock routes it to setFurniture
            case POKEMART -> MaterialTags.resolve(MaterialTags.FITTINGS_PC).stream().findFirst().orElse(null);
        };
    }

    /** A shop-front mat colour that hints at the trade. */
    /** What stands on a shop's counter where a pack supplies one ({@code #cityworld:shop/till}; empty as shipped). */
    public static List<Material> tills() {
        return MaterialTags.resolve(SHOP_TILL);
    }

    public static Material matFor(ShopTrade trade) {
        return switch (trade) {
            case BUTCHER -> Material.RED_CARPET;
            case FISHMONGER -> Material.LIGHT_BLUE_CARPET;
            case GREENGROCER, FLETCHER -> Material.LIME_CARPET;
            case APOTHECARY -> Material.MAGENTA_CARPET;
            case CARTOGRAPHER, COBBLER -> Material.BROWN_CARPET;
            case BUILDERS_MERCHANT, WEAPONSMITH -> Material.GRAY_CARPET;
            case ARMOURER -> Material.LIGHT_GRAY_CARPET;
            case TOOLSMITH -> Material.BLACK_CARPET;
            case DRAPER -> Material.PURPLE_CARPET;
            case BOOKSHOP -> Material.BLUE_CARPET;
            case NEWSAGENT -> Material.WHITE_CARPET;
            case POKEMART -> Material.RED_CARPET;
        };
    }
}
