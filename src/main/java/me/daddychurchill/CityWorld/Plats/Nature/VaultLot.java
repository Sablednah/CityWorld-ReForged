package me.daddychurchill.CityWorld.Plats.Nature;

import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.world.level.block.state.properties.Half;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.Support.Armoury;
import me.daddychurchill.CityWorld.Plugins.LootProvider;
import me.daddychurchill.CityWorld.Support.SupportBlocks;

/**
 * A rare Fallout-style Vault buried under high terrain (APOCALYPSE only) — a spawn-hub set piece. Built on
 * the buried-bunker machinery for seeding + repave-to-road, but with its own strata rule and hall so it
 * reads as a vault, not a bunker:
 *
 * <ul>
 * <li>the hollow Y-box is trimmed to ONLY the built hall band ({@link #isValidStrataY}), so the mountain
 *     above stays solid rock instead of a giant hollowed void;
 * <li>the hall gets finished concrete perimeter walls only where it meets rock (neighbour-aware), leaving
 *     the boundaries between connected vault chunks open so a run of them tiles into one hall;
 * <li>the entrance chunk drives a guaranteed ladder shaft up to the surface with a hatch + the cog door, so
 *     the vault is always reachable — the road-tunnel branch ({@link RoadThroughVaultLot}) is a bonus.</li>
 * </ul>
 *
 * <p>Four to eight levels ({@link #levels}, picked per vault and capped by the room above the world's floor):
 * the entry level and the rest below it, each furnished, and each worse than the one above — two more lights
 * in ten out and two more wear points in ten worn per level, fifteen points more spawner odds (owner,
 * 2026-10-10: "the last levels fully dark and fully worn and fully spawnered").
 */
public class VaultLot extends BunkerLot {

	/**
	 * The vault worsens floor by floor (owner, via the ZARP pack, 2026-09-25): every quarters, office,
	 * armoury and ammo container on floor {@code k} rolls its room's table on loot tier {@code k} — the room table plus {@code chests/vault_floor<k>},
	 * whose {@code vault_floor<k>_extra} is the per-floor hook a pack fills. Pooled furniture with storage
	 * goes through the end-of-lot pass, which asks this too.
	 */
	@Override
	public int lootTierAt(int y) {
		return tierForY(bottomOfBunker, y, levels);
	}

	/** The deepest loot tier shipped ({@code chests/vault_*_floor3}). */
	public static final int DEEPEST_LOOT_TIER = 3;

	/**
	 * The loot tier of level {@code k} (0 = the entry level) in a vault {@code levels} deep: the levels split evenly into
	 * the four tiers, entry tier included, so the entry level is always the plain tables and the bottom level always
	 * tier 3 however deep the vault (owner, 2026-10-18: eight levels are entry, entry, 1, 1, 2, 2, 3, 3; four are
	 * entry, 1, 2, 3).
	 */
	public static int lootTier(int k, int levels) {
		return Math.min(DEEPEST_LOOT_TIER, k * (DEEPEST_LOOT_TIER + 1) / Math.max(1, levels));
	}

	/** The loot tier of world height {@code y} inside this vault's bands ({@link #lootTier}); 0 outside every band. */
	static int tierForY(int bottom, int y, int levels) {
		for (int k = 1; k < levels; k++)
			if (y >= levelFloor(bottom, k) && y <= levelFloor(bottom, k) + 6)
				return lootTier(k, levels);
		return 0;
	}

	@Override
	public me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation defaultLoot() {
		return me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.VAULT_QUARTERS;
	}

    static final Material WALL = Material.LIGHT_GRAY_CONCRETE;
    static final Material FLOOR = Material.LIGHT_GRAY_CONCRETE;
    static final Material CEIL = Material.GRAY_CONCRETE;
    static final Material PILLAR = Material.IRON_BLOCK;
    /** A vault light still at full power: a sea lantern. The entry level is all of them; they thin out floor by
     *  floor ({@link #brightPercent}) and none are left from the sixth level down. */
    static final Material BRIGHT_LIGHT = Material.SEA_LANTERN;
    /** A failing vault light: an oxidized copper bulb, set lit ({@link #light}). Light 4 — a glow on the ceiling
     *  that is gone before it reaches the floor 5 below, so it never stops a spawner (a spawner's zombie needs
     *  block light 0 where it appears, and a sea lantern there shuts off every spawner in the room). */
    static final Material LIGHT = Material.OXIDIZED_COPPER_BULB;
    /** A dead one: a redstone lamp, unpowered. */
    static final Material DEAD_LIGHT = Material.REDSTONE_LAMP;

    static void light(SupportBlocks chunk, int x, int y, int z) {
        chunk.setBlock(x, y, z, LIGHT, true);
    }

    static final long VAULT_KEY = 246813579L; // distinct from BunkerLot's shared key

    private final boolean entrance;

    /** How many levels this vault has, the entry level included — the same for every chunk of it. */
    final int levels;

    public VaultLot(PlatMap platmap, int chunkX, int chunkZ, boolean firstOne) {
        super(platmap, chunkX, chunkZ, firstOne);
        this.entrance = firstOne; // the platmap's first buried lot drives the guaranteed surface entrance
        this.levels = levelsFor(platmap, bottomOfBunker);
    }

    static final int MIN_LEVELS = 4, MAX_LEVELS = 8;

    /**
     * Four to eight levels, one roll per vault — a vault never leaves its platmap, so the platmap's origin and the
     * world seed name it — then as many as fit: the deepest level's floor stays four blocks clear of the world's
     * floor (the ruined Nether twin's is y 0, where eight would reach y -7).
     */
    static int levelsFor(PlatMap platmap, int bottom) {
        long h = platmap.generator.getWorldSeed() ^ (platmap.originX * 341873128712L + platmap.originZ * 132897987541L);
        h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
        int levels = MIN_LEVELS + (int) Math.floorMod(h ^ (h >>> 32), (long) (MAX_LEVELS - MIN_LEVELS + 1));
        while (levels > 1 && levelFloor(bottom, levels - 1) - 1 < platmap.generator.worldMinY + 4)
            levels--;
        return levels;
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new VaultLot(platmap, chunkX, chunkZ, false);
    }

    @Override
    public long getConnectedKey() {
        return connectedkey = VAULT_KEY;
    }

    @Override
    public RoadLot repaveLot(CityWorldGenerator generator, PlatMap platmap) {
        return new RoadThroughVaultLot(platmap, chunkX, chunkZ, generator.connectedKeyForPavedRoads, false, this,
                entrance);
    }

    /** Only the built level bands are hollow; everything else stays solid rock (no hollowed-out mountain).
     *  The entrance lobby gets a taller top band; the levels below each sit in their own band. */
    @Override
    public boolean isValidStrataY(CityWorldGenerator generator, int blockX, int blockY, int blockZ) {
        return vaultIsValidStrataY(blockY, bottomOfBunker, topOfBunker, entrance, levels);
    }

    /** Floor of level {@code k} — the levels stack every 8 blocks below the entry level. */
    static int levelFloor(int bottom, int k) {
        return floorY(bottom) - 8 * k;
    }

    static boolean vaultIsValidStrataY(int blockY, int bottom, int top, boolean entrance, int levels) {
        int c0 = entrance ? lobbyCeilingY(bottom, top) : ceilingY(bottom, top); // level 0 is taller for the lobby
        if (blockY >= floorY(bottom) && blockY <= c0)
            return false;
        for (int k = 1; k < levels; k++) {
            int fk = levelFloor(bottom, k);
            if (blockY >= fk && blockY <= fk + 6)
                return false;
        }
        return true;
    }

    @Override
    public int getBottomY(CityWorldGenerator generator) {
        return levelFloor(bottomOfBunker, levels - 1) - 1; // extend down to cover the deepest level
    }

    @Override
    protected boolean isShaftableLevel(CityWorldGenerator generator, int blockY) {
        return false; // no mine shafts cutting through the vault
    }

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        // the vault has its own power: its lights burn (and fail floor by floor) whatever includeWorkingLights says
        me.daddychurchill.CityWorld.worldgen.CityWorldDataMaps.ownPower(() -> drawVault(generator, platmap, chunk, platX, platZ));
    }

    private void drawVault(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk, int platX, int platZ) {
        boolean[] walls = wallFlags(platmap, platX, platZ);
        int oX = chunk.getOriginX(), oZ = chunk.getOriginZ();
        if (entrance) {
            int num = vaultNumber();
            generateLobby(generator, chunk, chunkOdds, bottomOfBunker, topOfBunker, blockYs.getBlockY(2, 1), num, walls);
            generator.reportLocation("vault", "Vault " + num, chunk);
        } else {
            generateVaultHall(generator, chunkOdds, chunk, bottomOfBunker, topOfBunker, walls, oX, oZ);
        }
        generateLowerLevels(generator, chunkOdds, chunk, bottomOfBunker, levels, walls, oX, oZ, entrance, getChunkX(),
                getChunkZ());
    }

    /** The corridor-and-rooms levels beneath level 0, plus stairwell shafts down between levels (spread
     *  across interior chunks, not the entrance chunk's top level). */
    static void generateLowerLevels(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int bottom, int levels,
            boolean[] walls, int oX, int oZ, boolean entrance, int chunkX, int chunkZ) {
        for (int k = 1; k < levels; k++)
            generateLevel(generator, odds, chunk, levelFloor(bottom, k), levelFloor(bottom, k) + 6, walls, oX, oZ, k,
                    lootTier(k, levels));
        for (int k = 0; k < levels - 1; k++)
            if (!(entrance && k == 0) && Math.floorMod(chunkX * 7 + chunkZ * 13 + k * 29, 3) == 0)
                stairwellDown(chunk, levelFloor(bottom, k), levelFloor(bottom, k + 1));
        if (!entrance && hasLift(chunkX, chunkZ))
            generateLift(chunk, bottom, levels); // a rare full-height lift shaft in the NW quadrant (fixed on every level)
    }

    /** A few per big vault (uniform ~1 in 24). The NW quadrant of these chunks is a lift shaft on EVERY
     *  level. Uses a bit-mixed hash — a plain {@code cx*7+cz*13 mod 70} only fires on every 7th chunk-row,
     *  so whole vaults could miss it. */
    static boolean hasLift(int chunkX, int chunkZ) {
        int h = chunkX * 374761393 + chunkZ * 668265263;
        h = (h ^ (h >>> 15)) * 0x85ebca6b;
        return Math.floorMod(h ^ (h >>> 13), 24) == 0;
    }

    /** A lift in the NW quadrant spanning all levels: a concrete-lined shaft kept CLEAR (so a car could
     *  travel it) apart from a central guide rail + chain cables and a maintenance ladder run flush against
     *  them. Each level gets a door (with a threshold, no gantry poking into the shaft) onto the corridor and
     *  a hanging LIFT sign over it, and a parked iron box-car cabin sits at one middle level, aligned to it. */
    static void generateLift(SupportBlocks chunk, int bottom, int levels) {
        int topY = levelFloor(bottom, 0) + 6; // top level ceiling
        int botY = levelFloor(bottom, levels - 1); // deepest level floor

        // line the 3x3 shaft (interior x2-4, z2-4) top to bottom
        for (int y = botY; y <= topY + 1; y++) {
            for (int x = 1; x <= 5; x++) {
                chunk.setBlock(x, y, 1, WALL);
                chunk.setBlock(x, y, 5, WALL);
            }
            for (int z = 2; z <= 4; z++) {
                chunk.setBlock(1, y, z, WALL);
                chunk.setBlock(5, y, z, WALL);
            }
        }
        chunk.setBlocks(2, 5, botY, topY + 1, 2, 5, Material.AIR); // clear shaft, so the car can travel it
        chunk.setBlocks(3, botY + 1, topY, 3, WALL); // central guide rail (also the ladder's backing)
        chunk.setBlocks(3, botY + 1, topY, 2, Material.IRON_CHAIN); // cable chains flanking the rail
        chunk.setBlocks(3, botY + 1, topY, 4, Material.IRON_CHAIN);

        for (int k = 0; k < levels; k++) { // door + threshold + hanging sign on each level (no shaft gantry)
            int fy = levelFloor(bottom, k);
            chunk.setBlock(5, fy, 3, WALL); // threshold in the door frame (in the wall, clear of the shaft)
            chunk.setBlocks(5, fy + 1, fy + 3, 3, Material.AIR);
            chunk.setDoor(5, fy + 1, 3, Material.OAK_DOOR, BlockFace.EAST);
            chunk.setSignPost(6, fy + 3, 3, Material.OAK_HANGING_SIGN, BlockFace.EAST,
                    new String[] { "LIFT" }); // hangs over the door, corridor side
        }

        // a parked box-car cabin at a middle level — floor aligned to that level's door, 4 tall inside; solid
        // iron floor + roof, open inside so you can walk around, a lantern; the ladder passes through a
        // trapdoor hatch in the floor and the roof (the hatches are punched over the ladder after it is placed)
        int cf = levelFloor(bottom, 1 + Math.floorMod(botY / 7, Math.max(1, levels - 1)));
        chunk.setBlocks(2, 5, cf, cf + 1, 2, 5, Material.IRON_BLOCK); // car floor, level with the door
        chunk.setBlocks(2, 5, cf + 5, cf + 6, 2, 5, Material.IRON_BLOCK); // car roof (4 blocks of headroom)
        chunk.setBlocks(3, cf + 1, cf + 5, 2, Material.AIR); // clear the cables out of the car so it is walkable
        chunk.setBlocks(3, cf + 1, cf + 5, 4, Material.AIR);
        chunk.setHangingLantern(2, cf + 4, 3, Material.LANTERN);

        // a copper grate directly above + below each chain, representing its winch/anchor machinery
        for (int cz : new int[] { 2, 4 }) {
            chunk.setBlock(3, topY, cz, Material.COPPER_GRATE); // winch housing at the top of the chain
            chunk.setBlock(3, botY, cz, Material.COPPER_GRATE); // anchor block at the foot of the chain
        }

        // the maintenance ladder — flush in front of the doors, backed by the guide rail at (3,3), so you
        // climb it and step straight through each level's door (no landing needed)
        chunk.setLadder(4, botY + 1, topY, 3, BlockFace.EAST);
        // trapdoor hatches where the ladder passes through the car's floor + roof (open to climb through);
        // the floor hatch is TOP-half so it sits flush with the car floor, not sunk to the block's bottom
        chunk.setBlock(4, cf, 3, Material.BIRCH_TRAPDOOR, BlockFace.EAST, Half.TOP);
        chunk.setBlock(4, cf + 5, 3, Material.BIRCH_TRAPDOOR);
    }

    int vaultNumber() {
        return Math.floorMod(getChunkX() * 31 + getChunkZ() * 17, 100);
    }

    /** True for the chunk that carries the lobby, the ladder shaft and the surface hut (see {@link #surfaceHut}). */
    /** How many levels this vault has, the entry level included. */
    public int getLevels() {
        return levels;
    }

    public boolean isEntrance() {
        return entrance;
    }

    /** The number on this vault's signs ("VAULT 42") and in its announcement. */
    public int getVaultNumber() {
        return vaultNumber();
    }

    /** Chunk-local x/z of the block outside the hut's door, where a path to the vault ends: the door is at
     *  (2, 3) facing south and {@link #surfaceHut} clears this step. */
    public static final int DOORSTEP_X = 2, DOORSTEP_Z = 4;

    /** Walkable floor of the hall (one above the box bottom, where the entry ladder lands). */
    static int floorY(int bottom) {
        return bottom + 1;
    }

    /** Ceiling of the hall — a ~6-high room, clamped inside the box. */
    static int ceilingY(int bottom, int top) {
        return Math.min(bottom + 7, top - 1);
    }

    /** Ceiling of the entrance lobby — taller than the hall, so the big door + decor read as grand. */
    static int lobbyCeilingY(int bottom, int top) {
        return Math.min(bottom + 12, top - 1);
    }

    /** {N, S, E, W}: true where this chunk faces rock (not another vault chunk) and so wants a finished wall. */
    static boolean[] wallFlags(PlatMap platmap, int platX, int platZ) {
        return new boolean[] { !isVault(lotAt(platmap, platX, platZ - 1)), !isVault(lotAt(platmap, platX, platZ + 1)),
                !isVault(lotAt(platmap, platX + 1, platZ)), !isVault(lotAt(platmap, platX - 1, platZ)) };
    }

    private static boolean isVault(PlatLot lot) {
        return lot instanceof VaultLot || lot instanceof RoadThroughVaultLot;
    }

    private static PlatLot lotAt(PlatMap platmap, int x, int z) {
        if (x < 0 || x >= PlatMap.Width || z < 0 || z >= PlatMap.Width)
            return null;
        return platmap.getLot(x, z);
    }

    /** The vault interior of one chunk: the corridor-and-rooms level. */
    static void generateVaultHall(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int bottom, int top, boolean[] wall, int oX, int oZ) {
        generateLevel(generator, odds, chunk, floorY(bottom), ceilingY(bottom, top), wall, oX, oZ, 0, 0);
    }

    /**
     * One vault level in the hollow band {@code [floorY, ceilY]}: a central 2-wide cross corridor that
     * reaches all four chunk edges (so connected chunks tile into one navigable corridor grid — the "maze"),
     * with a room in each quadrant opening onto the corridor through a doorway. Quadrants are furnished by
     * {@link #furnishRoom} into living quarters, offices, labs, storage, hydroponics or a mess hall, and
     * some chunks carry a full-height lift shaft in their NW quadrant. Corridor centre is x/z 7-8 so it
     * lines up with the centre-positioned lobby door.
     *
     * <p>{@code depth} is the floor index (0 = the entry level, {@link #levels}-1 the deepest) and the
     * vault worsens with it: more lights out, more wear, spawners in the rooms, and richer loot tiers —
     * see {@link #lightAt}, {@link #dressLevel} and {@link #haunt}. Its containers roll loot tier {@code tier}
     * ({@link #lootTier}): the vault's depth spread over the tiers, not the floor index itself.
     */
    static void generateLevel(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int floorY, int ceilY, boolean[] wall, int oX, int oZ,
            int depth, int tier) {
        chunk.setLayer(floorY, FLOOR);
        chunk.setLayer(ceilY, CEIL);
        chunk.setBlocks(0, 16, floorY + 1, ceilY, 0, 16, Material.AIR); // clear

        // partition into a cross corridor (x7-8, z7-8) + four quadrant rooms
        for (int z = 0; z < 16; z++)
            if (z < 7 || z > 8) {
                chunk.setBlocks(6, floorY + 1, ceilY, z, WALL);
                chunk.setBlocks(9, floorY + 1, ceilY, z, WALL);
            }
        for (int x = 0; x < 16; x++)
            if (x < 7 || x > 8) {
                chunk.setBlocks(x, floorY + 1, ceilY, 6, WALL);
                chunk.setBlocks(x, floorY + 1, ceilY, 9, WALL);
            }
        // a doorway from each quadrant room onto the corridor
        chunk.setBlocks(6, 7, floorY + 1, floorY + 4, 2, 4, Material.AIR); // NW
        chunk.setBlocks(9, 10, floorY + 1, floorY + 4, 2, 4, Material.AIR); // NE
        chunk.setBlocks(6, 7, floorY + 1, floorY + 4, 12, 14, Material.AIR); // SW
        chunk.setBlocks(9, 10, floorY + 1, floorY + 4, 12, 14, Material.AIR); // SE

        // finished perimeter walls only on rock-facing sides (so the vault edge isn't bare rock)
        if (wall[0])
            chunk.setBlocks(0, 16, floorY + 1, ceilY, 0, 1, WALL);
        if (wall[1])
            chunk.setBlocks(0, 16, floorY + 1, ceilY, 15, 16, WALL);
        if (wall[2])
            chunk.setBlocks(15, 16, floorY + 1, ceilY, 0, 16, WALL);
        if (wall[3])
            chunk.setBlocks(0, 1, floorY + 1, ceilY, 0, 16, WALL);

        // lights — corridor ceiling + each room; the deeper the floor, the more of them are dead
        for (int[] p : new int[][] { { 7, 3 }, { 8, 12 }, { 3, 7 }, { 12, 8 }, { 3, 3 }, { 12, 3 }, { 3, 12 },
                { 12, 12 } })
            lightAt(chunk, p[0], ceilY, p[1], depth, oX, oZ);

        // a weathered copper trim band along the corridor walls (Fallout-industrial, rusted with age) — only
        // where there's actually a wall, so it never floats in the corridor or a doorway
        for (int i = 0; i < 16; i++) {
            trimAt(chunk, 6, floorY + 4, i, oX + 6, oZ + i);
            trimAt(chunk, 9, floorY + 4, i, oX + 9, oZ + i);
            trimAt(chunk, i, floorY + 4, 6, oX + i, oZ + 6);
            trimAt(chunk, i, floorY + 4, 9, oX + i, oZ + 9);
        }

        // divide some merged rooms into smaller isolated rooms (coherent via the corner hash) so room sizes
        // vary — a divided quadrant walls its corner-facing edges; an open one stays merged into a big hall
        divideQuadrant(generator, odds, chunk, floorY, ceilY, 0, 5, 0, 5, oX, oZ); // NW, corner (oX,oZ)
        divideQuadrant(generator, odds, chunk, floorY, ceilY, 10, 15, 0, 5, oX + 16, oZ); // NE
        divideQuadrant(generator, odds, chunk, floorY, ceilY, 0, 5, 10, 15, oX, oZ + 16); // SW
        divideQuadrant(generator, odds, chunk, floorY, ceilY, 10, 15, 10, 15, oX + 16, oZ + 16); // SE

        // furnish each quadrant — the room TYPE is keyed to the chunk-corner it belongs to, so all four
        // quadrants of a room merged across chunk boundaries agree and it reads as one coherent room
        furnishRoom(generator, odds, chunk, floorY, 1, 5, 1, 5, oX, oZ, depth, tier); // NW quadrant -> corner (oX, oZ)
        furnishRoom(generator, odds, chunk, floorY, 10, 14, 1, 5, oX + 16, oZ, depth, tier); // NE -> (oX+16, oZ)
        furnishRoom(generator, odds, chunk, floorY, 1, 5, 10, 14, oX, oZ + 16, depth, tier); // SW -> (oX, oZ+16)
        furnishRoom(generator, odds, chunk, floorY, 10, 14, 10, 14, oX + 16, oZ + 16, depth, tier); // SE -> (oX+16, oZ+16)

        dressLevel(chunk, floorY, ceilY, oX, oZ, depth);
        haunt(generator, odds, chunk, floorY, ceilY, oX, oZ, depth);
    }

    private static final int[] BRIGHT_PERCENT = { 100, 70, 40, 20, 8 };
    private static final int[] DEAD_PERCENT = { 0, 0, 10, 30, 50, 70, 85, 93 };

    /** Of a hundred lights on floor {@code depth}, how many still burn at full power: all on the entry level, then
     *  fewer each floor down, none from the sixth level. */
    static int brightPercent(int depth) {
        return depth < BRIGHT_PERCENT.length ? BRIGHT_PERCENT[depth] : 0;
    }

    /** Of a hundred lights on floor {@code depth}, how many are out: none on the first two levels, then more each
     *  floor down — most by the sixth level, over nine in ten on the eighth. The rest glow dim ({@link #LIGHT}). */
    static int deadPercent(int depth) {
        return DEAD_PERCENT[Math.min(depth, DEAD_PERCENT.length - 1)];
    }

    static final int BRIGHT = 0, DIM = 1, DEAD = 2;

    /** Whether the light at world column ({@code wx}, {@code wz}) on floor {@code depth} is bright, dim or dead —
     *  deterministic, mixed so neighbouring fittings don't fall in stripes. */
    static int lightKind(int wx, int wz, int depth, int salt) {
        int h = wx * 374761393 + wz * 668265263 + depth * 972897521 + salt * 1103515245;
        h = (h ^ (h >>> 13)) * 1274126177;
        int roll = Math.floorMod(h ^ (h >>> 16), 100);
        if (roll < deadPercent(depth))
            return DEAD;
        return roll >= 100 - brightPercent(depth) ? BRIGHT : DIM;
    }

    /** How many of ten wear points are worn on floor {@code depth}: none on the entry level, two more each floor
     *  down, all of them from the sixth level on. */
    static int wornInTen(int depth) {
        return Math.min(10, 2 * depth);
    }

    /** The odds a room on floor {@code depth} has a spawner: none on the entry level, fifteen points more each
     *  floor down, every room from the eighth. */
    static int spawnerPercent(int depth) {
        return Math.min(100, 15 * depth);
    }

    /** A ceiling light: bright on the entry level and, floor by floor, more often dim ({@link #lightKind}) and
     *  then dead — an unpowered redstone lamp (the fitting still there, the power gone), or on the lower floors
     *  smashed out entirely. */
    private static void lightAt(SupportBlocks chunk, int x, int ceilY, int z, int depth, int oX, int oZ) {
        int kind = lightKind(oX + x, oZ + z, depth, 1);
        if (kind == BRIGHT)
            chunk.setBlock(x, ceilY, z, BRIGHT_LIGHT);
        else if (kind == DIM)
            light(chunk, x, ceilY, z);
        else if (depth >= 2 && ((oX + x + oZ + z) & 1) == 1)
            chunk.setBlock(x, ceilY, z, CEIL); // smashed: nothing left in the socket
        else
            chunk.setBlock(x, ceilY, z, DEAD_LIGHT);
    }

    /**
     * Spawners in the rooms, more of them the deeper you go: none on the entry level, then fifteen points more
     * of the rooms each floor down ({@link #spawnerPercent}). Zombies, with skeletons joining from the fourth floor. Out in the
     * open (the vault reads as overrun, not booby-trapped), on a floor cell the furniture left free. A room that
     * gets one has its own ceiling light dimmed if it was still bright, so the spawner can work.
     * Gated on {@code spawnersInBunkers} like the bunkers this lot grew from.
     */
    static void haunt(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int floorY, int ceilY, int oX, int oZ, int depth) {
        int d = depth;
        if (d == 0 || !generator.getSettings().spawnersInBunkers)
            return;
        int fy = floorY + 1;
        for (int[] room : new int[][] { { 1, 5, 1, 5 }, { 10, 14, 1, 5 }, { 1, 5, 10, 14 }, { 10, 14, 10, 14 } }) {
            int h = (oX + room[0]) * 374761393 + (oZ + room[2]) * 668265263 + depth * 972897521;
            h = (h ^ (h >>> 13)) * 1274126177;
            if (Math.floorMod(h ^ (h >>> 16), 100) >= spawnerPercent(d))
                continue;
            me.daddychurchill.CityWorld.compat.EntityType mob = d >= 3 && (h & 4) != 0
                    ? me.daddychurchill.CityWorld.compat.EntityType.SKELETON
                    : me.daddychurchill.CityWorld.compat.EntityType.ZOMBIE;
            for (int[] c : new int[][] { { room[0] + 2, room[2] + 2 }, { room[1] - 2, room[3] - 2 },
                    { room[0] + 2, room[3] - 2 }, { room[1] - 2, room[2] + 2 } })
                if (chunk.isEmpty(c[0], fy, c[1]) && chunk.isEmpty(c[0], fy + 1, c[1]) && !chunk.isEmpty(c[0], fy - 1, c[1])) {
                    generator.spawnProvider.setSpawner(generator, chunk, odds, c[0], fy, c[1], mob, true);
                    int lx = room[0] + 2, lz = room[2] + 2; // the room's own ceiling light (see generateLevel)
                    if (chunk.isType(lx, ceilY, lz, BRIGHT_LIGHT))
                        light(chunk, lx, ceilY, lz);
                    break;
                }
        }
    }

    /** The abandoned-vault dressing (Fallout × Black-Mesa): hanging industrial lanterns down the corridor, and
     *  decay — creeping moss, cobwebs, the odd broken light — sparse on the entry level, worn in but still lit
     *  and navigable, and heavier floor by floor: more wear points, more of them worn, corridor lanterns gone
     *  from their chains, crumbled floor, cracked walls, standing water on the deepest floors. */
    static void dressLevel(SupportBlocks chunk, int floorY, int ceilY, int oX, int oZ, int depth) {
        hangLantern(chunk, 7, ceilY, 3, depth, oX, oZ); // industrial lanterns down the two corridor arms
        hangLantern(chunk, 8, ceilY, 12, depth, oX, oZ);
        hangLantern(chunk, 3, ceilY, 8, depth, oX, oZ);
        hangLantern(chunk, 12, ceilY, 7, depth, oX, oZ);
        for (int[] c : new int[][] { { 2, 2 }, { 13, 2 }, { 2, 13 }, { 13, 13 } }) // wear in the room corners
            wear(chunk, floorY, ceilY, c[0], c[1], oX, oZ, depth);
        if (depth >= 1)
            for (int[] c : new int[][] { { 4, 4 }, { 11, 4 }, { 4, 11 }, { 11, 11 } }) // and further into the rooms
                wear(chunk, floorY, ceilY, c[0], c[1], oX, oZ, depth);
        if (depth >= 2)
            for (int[] c : new int[][] { { 2, 4 }, { 13, 4 }, { 2, 11 }, { 13, 11 }, { 7, 5 }, { 8, 10 } }) // and the corridor
                wear(chunk, floorY, ceilY, c[0], c[1], oX, oZ, depth);
    }

    /** A corridor lantern on its chain while it still has full power ({@link #lightKind}, as the ceiling lights);
     *  a failing one is a dim bulb up against the ceiling, and a dead one just the chain its lantern hung from. */
    private static void hangLantern(SupportBlocks chunk, int x, int ceilY, int z, int depth, int oX, int oZ) {
        if (!chunk.isEmpty(x, ceilY - 1, z) || !chunk.isEmpty(x, ceilY - 2, z))
            return; // only where the corridor is actually open below the ceiling
        int kind = lightKind(oX + x, oZ + z, depth, 2);
        if (kind == BRIGHT) {
            chunk.setBlock(x, ceilY - 1, z, Material.IRON_CHAIN);
            chunk.setHangingLantern(x, ceilY - 2, z, Material.LANTERN);
        } else if (kind == DIM)
            light(chunk, x, ceilY - 1, z);
        else
            chunk.setBlock(x, ceilY - 1, z, Material.IRON_CHAIN);
    }

    /** A little decay at one point, deterministic — on the entry level mostly nothing, occasionally a cobweb up
     *  in the corner, a patch of creeping moss, or a burnt-out light; deeper floors are worn more often and in
     *  worse ways (crumbled floor, a cracked wall, standing water). */
    private static void wear(SupportBlocks chunk, int floorY, int ceilY, int x, int z, int oX, int oZ, int depth) {
        int d = Math.min(depth, 3); // how bad the wear can be: the four kinds the entry level never gets open up by floor 3
        int h = (oX + x) * 5 + (oZ + z) * 11 + depth * 23;
        if (Math.floorMod(h * 7, 10) >= wornInTen(depth))
            return;
        switch (Math.floorMod(h, d == 0 ? 3 : 4 + d)) {
        case 0 -> {
            if (chunk.isEmpty(x, ceilY - 1, z))
                chunk.setBlock(x, ceilY - 1, z, Material.COBWEB);
        }
        case 1 -> put(chunk, x, floorY + 1, z, Material.MOSS_CARPET);
        case 2 -> {
            if (chunk.isEmpty(x, ceilY - 1, z))
                chunk.setBlock(x, ceilY - 1, z, LIGHT); // a burnt-out light: an unlit bulb hanging off the ceiling
        }
        case 3 -> { // crumbled floor: the concrete gone to gravel
            if (chunk.isEmpty(x, floorY + 1, z) && !chunk.isEmpty(x, floorY, z))
                chunk.setBlock(x, floorY, z, Material.GRAVEL);
        }
        case 4 -> { // a cracked wall beside the point, whichever of the four neighbours is wall
            for (int[] n : new int[][] { { x - 1, z }, { x + 1, z }, { x, z - 1 }, { x, z + 1 } })
                if (n[0] >= 0 && n[0] < 16 && n[1] >= 0 && n[1] < 16 && !chunk.isEmpty(n[0], floorY + 2, n[1])) {
                    chunk.setBlock(n[0], floorY + 2, n[1], Material.CRACKED_STONE_BRICKS);
                    if (d >= 3)
                        chunk.setBlock(n[0], floorY + 1, n[1], Material.MOSSY_STONE_BRICKS);
                    break;
                }
        }
        case 5 -> { // standing water: a puddle sunk into the floor (the rock under it is solid)
            if (chunk.isEmpty(x, floorY + 1, z) && !chunk.isEmpty(x, floorY, z) && !chunk.isEmpty(x, floorY - 1, z))
                chunk.setBlock(x, floorY, z, Material.WATER);
        }
        case 6 -> { // a web and moss together: nobody has walked here in years
            if (chunk.isEmpty(x, ceilY - 1, z))
                chunk.setBlock(x, ceilY - 1, z, Material.COBWEB);
            put(chunk, x, floorY + 1, z, Material.MOSS_CARPET);
        }
        default -> {
        }
        }
    }

    private static void trimAt(SupportBlocks chunk, int x, int y, int z, int wx, int wz) {
        if (chunk.isEmpty(x, y, z))
            return;
        chunk.setBlock(x, y, z, switch (Math.floorMod(wx * 3 + wz * 7, 6)) {
        case 0 -> Material.OXIDIZED_CUT_COPPER;
        case 1 -> Material.WEATHERED_CUT_COPPER;
        case 2, 3 -> Material.EXPOSED_CUT_COPPER;
        default -> Material.CUT_COPPER;
        });
    }

    static final Material[] BEDS = { Material.WHITE_BED, Material.LIGHT_GRAY_BED, Material.LIGHT_BLUE_BED };

    /**
     * Furnish one quadrant. The room TYPE comes from the chunk-corner {@code (cornerX, cornerZ)} this
     * quadrant belongs to (so merged rooms are coherent); the per-quadrant layout varies by its own
     * position. Fallout-industrial × Black-Mesa mix: mostly living quarters, some labs/offices, the odd
     * hydroponics or mess. Everything is guarded with empty-cell checks so nothing lands in a wall/doorway.
     */
    static void furnishRoom(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int floorY, int x1, int x2, int z1, int z2, int cornerX,
            int cornerZ, int depth, int tier) {
        int fy = floorY + 1; // furniture stands on the floor
        // corners are multiples of 16, so hashing them raw is always even (types 7/9 never hit); divide to a
        // chunk index first so every type can occur. Mix in floorY so the type varies by level (each level
        // isn't a copy of the one above) — still coherent since a merged room lives within one level.
        int type = Math.floorMod((cornerX / 16) * 13 + (cornerZ / 16) * 7 + floorY, 10);
        // a room file's room where this room takes one (7.6, cityworld:room): `vault/quarters`, `vault/office`,
        // `vault/lab`, `vault/armoury`, `vault/mess`, or `vault` for any of them (not the hydroponics bay, which is
        // its floor). The four quadrants of a merged room take the same file, each laid out against its own two
        // walls (the corridor's); a doorway's cell is kept clear. The room keeps its loot: its chest goes in after.
        String use = switch (type) {
        case 0, 1, 2, 3 -> "quarters";
        case 4, 5 -> "office";
        case 6 -> "lab";
        case 7 -> "armoury";
        case 8 -> null;
        default -> "mess";
        };
        if (use != null && chunk instanceof RealBlocks real && fileRoom(generator, real, use, fy, x1, x2, z1, z2,
                cornerX, cornerZ)) {
            LootProvider.LootLocation loot = switch (type) {
            case 0, 1, 2, 3 -> LootProvider.LootLocation.VAULT_QUARTERS;
            case 4, 5 -> LootProvider.LootLocation.VAULT_OFFICE;
            case 7 -> LootProvider.LootLocation.VAULT_ARMOURY;
            default -> null;
            };
            // in the first free corner, the far ones first (the near ones are the room's middle)
            if (loot != null)
                for (int[] c : new int[][] { { x1 == 1 ? x2 : x1, z1 == 1 ? z2 : z1 }, { x1 == 1 ? x2 : x1, z1 == 1 ? z1 : z2 },
                        { x1 == 1 ? x1 : x2, z1 == 1 ? z2 : z1 } })
                    if (chunk.isEmpty(c[0], fy, c[1]) && !chunk.isEmpty(c[0], fy - 1, c[1])) {
                        putLoot(generator, odds, chunk, c[0], fy, c[1], Material.CHEST, loot, tier);
                        break;
                    }
            return;
        }
        switch (type) {
        case 0, 1, 2, 3 -> livingQuarters(generator, odds, chunk, fy, x1, x2, z1, z2, tier);
        case 4, 5 -> office(generator, odds, chunk, fy, x1, x2, z1, z2, tier);
        case 6 -> lab(generator, odds, chunk, fy, x1, x2, z1, z2);
        case 7 -> armoury(generator, odds, chunk, fy, x1, x2, z1, z2, tier);
        case 8 -> hydroponics(chunk, floorY, x1, x2, z1, z2, depth);
        default -> messHall(generator, odds, chunk, fy, x1, x2, z1, z2); // 9
        }
    }

    /** What a vault's own furnishing of a room weighs against the room files offered for it. */
    private static final int OWN_ROOM_WEIGHT = 3;

    /**
     * A quadrant furnished from a room file, if this room takes one. A quadrant's real walls are the two it shares
     * with the corridors (x 6 and 9, z 6 and 9); its other two sides are the middle of the merged room, or a wall
     * {@link #divideQuadrant} built on the chunk's edge. A cell beside a gap in a corridor wall is a doorway's.
     */
    private static boolean fileRoom(CityWorldGenerator generator, RealBlocks chunk, String use, int fy, int x1, int x2,
            int z1, int z2, int cornerX, int cornerZ) {
        boolean west = x1 < 8, north = z1 < 8; // which quadrant: its corridor walls are on the far sides
        int wallX = west ? x2 + 1 : x1 - 1, wallZ = north ? z2 + 1 : z1 - 1;
        java.util.List<BlockFace> walls = java.util.List.of(west ? BlockFace.EAST : BlockFace.WEST,
                north ? BlockFace.SOUTH : BlockFace.NORTH);
        int height = 0;
        while (height < 8 && chunk.isEmpty(west ? x1 : x2, fy + height, north ? z1 : z2))
            height++;
        if (height < 2)
            return false;
        return me.daddychurchill.CityWorld.worldgen.RoomFiles.drawNamedRoom(generator, chunk,
                java.util.List.of("vault", "vault/" + use), OWN_ROOM_WEIGHT, x1, x2, fy, z1, z2, height + 1, walls,
                cornerX, cornerZ,
                (cx, cz) -> cx == (west ? x2 : x1) && chunk.isEmpty(wallX, fy, cz)
                        || cz == (north ? z2 : z1) && chunk.isEmpty(cx, fy, wallZ));
    }

    private static void messHall(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int fy, int x1, int x2, int z1, int z2) {
        int tx = x1 + 1, tz = z1 + 1; // a dining table with chairs, and a bit of kitchen
        if (chunk.isEmpty(tx, fy, tz) && !chunk.isEmpty(tx, fy - 1, tz))
            chunk.setTable(tx, fy, tz, Material.QUARTZ_PILLAR, Material.SMOOTH_QUARTZ_SLAB);
        chairAt(chunk, tx - 1, fy, tz, BlockFace.WEST);
        chairAt(chunk, tx + 1, fy, tz, BlockFace.EAST);
        putLoot(generator, odds, chunk, x2, fy, z1, Material.BARREL, LootProvider.LootLocation.FOOD); // kitchen store
        // stocked from before the fall: the vault kept its power and its seals, so its store is a modern kitchen's,
        // even in a ruined world (owner, 2026-10-27)
        if (chunk instanceof me.daddychurchill.CityWorld.Support.RealBlocks real)
            me.daddychurchill.CityWorld.Support.ContainerLoot.restockAt(real, x2, fy, z1,
                    me.daddychurchill.CityWorld.Plugins.LootProvider_LootTable.styled("modern",
                            LootProvider.LootLocation.FOOD, odds.getRandomLong(), generator.getSettings().oddsOfFinds)
                            .identifier().toString(), odds);
        put(chunk, x2, fy, z2, Material.CAULDRON); // a pot
    }

    private static void chairAt(SupportBlocks chunk, int x, int fy, int z, BlockFace facing) {
        if (chunk.isEmpty(x, fy, z) && !chunk.isEmpty(x, fy - 1, z)) {
            // the vault light pass: pooled chairs where a mod supplies them, quartz stairs kept
            // as the retro-vault fallback. Stair facing = backrest; pooled chairs look opposite.
            Material chair = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
                    me.daddychurchill.CityWorld.Support.FurnitureTags.CHAIR,
                    new Odds(x * 341873128L + z * 132897987L));
            if (chair != null)
                chunk.setBlock(x, fy, z, chair, me.daddychurchill.CityWorld.Support.FurnitureTags
                        .facingFor(chair, facing.getOppositeFace()));
            else
                chunk.setBlock(x, fy, z, Material.QUARTZ_STAIRS, facing);
        }
    }

    /**
     * A container with a loot table, placed under the same "only on solid ground, only into air" guard
     * as {@link #put}. The vault's footlockers, filing cabinets and stores used to be bare blocks — a
     * findable landmark behind a blast door whose every container was empty.
     */
    private static void putLoot(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int x, int y,
            int z, Material m, LootProvider.LootLocation loot) {
        putLoot(generator, odds, chunk, x, y, z, m, loot, 0);
    }

    /** As above on loot tier {@code depth}: floor {@code k}'s containers roll {@code <table>_floor<k>}. */
    private static void putLoot(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int x, int y,
            int z, Material m, LootProvider.LootLocation loot, int depth) {
        if (chunk.isEmpty(x, y, z) && !chunk.isEmpty(x, y - 1, z))
            chunk.setChest(generator, x, y, z, odds, generator.lootProvider, loot, m, depth);
    }

    private static void put(SupportBlocks chunk, int x, int y, int z, Material m) {
        if (chunk.isEmpty(x, y, z) && !chunk.isEmpty(x, y - 1, z))
            chunk.setBlock(x, y, z, m);
    }

    /** Wall a quadrant's chunk-boundary (corner-facing) edges so a merged room breaks into smaller isolated
     *  rooms — decided by the corner hash so all four quadrants of a merged room agree. ~Half stay open. */
    static void divideQuadrant(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int floorY, int ceilY, int x1, int x2, int z1, int z2,
            int cornerX, int cornerZ) {
        int h = cornerX * 374761393 + cornerZ * 668265263 + floorY * 972897521; // + floorY so it varies by level
        h = (h ^ (h >>> 13)) * 1274126177;
        if ((h & 1) != 0)
            return; // ~half the merged rooms stay open (big); the rest divide into smaller rooms
        int xe = x1 == 0 ? 0 : 15; // the chunk-edge on the corner side
        int ze = z1 == 0 ? 0 : 15;
        for (int z = z1; z <= z2; z++)
            chunk.setBlocks(xe, floorY + 1, ceilY, z, WALL);
        for (int x = x1; x <= x2; x++)
            chunk.setBlocks(x, floorY + 1, ceilY, ze, WALL);
    }

    private static void livingQuarters(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int fy, int x1, int x2, int z1, int z2,
            int depth) {
        if (z1 + 1 <= z2 && chunk.isEmpty(x1, fy, z1) && chunk.isEmpty(x1, fy, z1 + 1)
                && !chunk.isEmpty(x1, fy - 1, z1))
            chunk.setBed(x1, fy, z1, BEDS[Math.floorMod(x1 + z1, BEDS.length)], BlockFace.SOUTH); // head to the wall
        putLoot(generator, odds, chunk, x2, fy, z1, Material.CHEST, LootProvider.LootLocation.VAULT_QUARTERS, depth); // footlocker
        put(chunk, x1, fy, z2, Material.CRAFTING_TABLE);
        put(chunk, x2, fy, z2, Material.POTTED_FERN);
    }

    private static void office(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int fy, int x1, int x2, int z1, int z2,
            int depth) {
        Material vDesk = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
                me.daddychurchill.CityWorld.Support.FurnitureTags.DESK, odds);
        if (vDesk != null && chunk.isEmpty(x1, fy, z1) && !chunk.isEmpty(x1, fy - 1, z1))
            chunk.setBlock(x1, fy, z1, vDesk,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(vDesk, BlockFace.EAST));
        else
            put(chunk, x1, fy, z1, Material.QUARTZ_BLOCK); // desk
        // the terminal: a pooled computer IS a vault terminal; the lectern stays the fallback
        Material term = me.daddychurchill.CityWorld.Support.FurnitureTags.pick(
                me.daddychurchill.CityWorld.Support.FurnitureTags.COMPUTER, odds);
        if (term != null && chunk.isEmpty(x1, fy + 1, z1))
            chunk.setBlock(x1, fy + 1, z1, term,
                    me.daddychurchill.CityWorld.Support.FurnitureTags.facingFor(term, BlockFace.EAST));
        else
            put(chunk, x1, fy + 1, z1, Material.LECTERN); // a terminal on it
        if (chunk.isEmpty(x1 + 1, fy, z1) && !chunk.isEmpty(x1 + 1, fy - 1, z1))
            chairAt(chunk, x1 + 1, fy, z1, BlockFace.EAST); // chair facing the desk
        putLoot(generator, odds, chunk, x2, fy, z2, Material.CHEST, LootProvider.LootLocation.VAULT_OFFICE, depth); // filing
        putLoot(generator, odds, chunk, x2, fy, z1, Material.BARREL, LootProvider.LootLocation.VAULT_OFFICE, depth);
    }

    private static void lab(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int fy, int x1, int x2, int z1, int z2) {
        put(chunk, x1, fy, z1, Material.BREWING_STAND);
        put(chunk, x1 + 1, fy, z1, Material.CAULDRON);
        put(chunk, x2, fy, z2, Material.CHISELED_BOOKSHELF);
        put(chunk, x2, fy, z1, Material.CRAFTING_TABLE);
        put(chunk, x1, fy, z2, Material.COPPER_BULB); // a lit lab lamp
    }

    /**
     * The armoury, with an identity: a weapon rack of item frames along one wall, armour stands wearing
     * bits of a set along another, ammunition on shelves and in crates along a third, and the two
     * armoury chests. It used to be a row of barrels indistinguishable from the office next door
     * (owner, 2026-09-25).
     *
     * <p>Everything a gun mod would want to add is a tag or a table: weapons in the frames come from the
     * item tag {@code #cityworld:armoury/weapons}, the stands' armour from {@code #cityworld:armoury/armour},
     * the shelves and crates roll {@code cityworld:chests/vault_ammo} (with its {@code _extra} hook), and
     * the chests keep {@code vault_armoury}.
     */
    private static void armoury(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int fy, int x1, int x2, int z1, int z2,
            int depth) {
        RealBlocks real = chunk instanceof RealBlocks r ? r : null;
        // the weapon rack: frames at eye height on whichever of the room's walls actually backs them
        int racked = 0;
        for (int x = x1; x <= x2 && real != null; x++)
            if (Armoury.weaponFrame(real, odds, x, fy + 1, z1, BlockFace.NORTH))
                racked++;
        if (racked == 0 && real != null)
            for (int z = z1; z <= z2; z++)
                Armoury.weaponFrame(real, odds, x1, fy + 1, z, BlockFace.WEST);
        // the stands, along the side wall, a cell apart
        for (int z = z1 + 1; z <= z2 && real != null; z += 2)
            if (chunk.isEmpty(x2, fy, z) && chunk.isEmpty(x2, fy + 1, z) && !chunk.isEmpty(x2, fy - 1, z))
                Armoury.armourStand(real, odds, x2, fy, z, BlockFace.WEST);
        // ammunition: crates along the far wall with a shelf over each where a shelf block exists
        for (int x = x1; x <= x2 - 1; x += 2) {
            putLoot(generator, odds, chunk, x, fy, z2, Material.BARREL, LootProvider.LootLocation.VAULT_AMMO, depth);
            if (real != null)
                Armoury.ammoShelf(real, odds, x, fy + 1, z2, BlockFace.SOUTH, depth);
        }
        putLoot(generator, odds, chunk, x2, fy, z2, Material.CHEST, LootProvider.LootLocation.VAULT_ARMOURY, depth);
        putLoot(generator, odds, chunk, x1, fy, z1 + 1, Material.CHEST, LootProvider.LootLocation.VAULT_ARMOURY, depth);
    }

    private static final Material[] CROPS = { Material.WHEAT, Material.CARROTS, Material.POTATOES,
            Material.BEETROOTS };

    private static void hydroponics(SupportBlocks chunk, int floorY, int x1, int x2, int z1, int z2, int depth) {
        Material crop = CROPS[Math.floorMod(x1 * 3 + z1 * 5 + floorY, CROPS.length)]; // varied by bay + level
        int ceilY = floorY + 6;
        // a bay's grow-lights fail together, as the floor's ceiling lights do; only a bay still at full power keeps
        // its crops (they need light 8 or more to stand, so under a dim or dead light they would only pop off when
        // it ticks)
        int kind = lightKind(chunk.getOriginX() + x1, chunk.getOriginZ() + z1, depth, 3);
        boolean working = kind == BRIGHT;
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++) {
                boolean water = ((x - x1) & 1) == 1; // alternating water channels
                chunk.setBlock(x, floorY, z, water ? Material.WATER : Material.FARMLAND);
                if (working && !water && chunk.isEmpty(x, floorY + 1, z))
                    chunk.setBlock(x, floorY + 1, z, crop, 1.0); // fully grown
                // grow-lights in the ceiling so the crops get enough light and do not pop off
                if ((x - x1) % 2 == 0 && (z - z1) % 2 == 0) {
                    if (kind == DIM)
                        light(chunk, x, ceilY, z);
                    else
                        chunk.setBlock(x, ceilY, z, working ? BRIGHT_LIGHT : DEAD_LIGHT);
                }
            }
    }

    /** A ladder shaft in the SE room dropping from this level ({@code floorY1}) to the one below
     *  ({@code floorY2}) — the "lift" down between levels. */
    static void stairwellDown(SupportBlocks chunk, int floorY1, int floorY2) {
        int x = 12, z = 12; // inside the SE quadrant room
        chunk.setBlocks(x - 1, floorY2, floorY1 + 1, z, WALL); // solid backing for the ladder across both levels
        chunk.setBlocks(x, floorY2 + 1, floorY1 + 1, z, Material.AIR); // the shaft (a hole through the level-1 floor)
        chunk.setBlocks(x, floorY2 + 1, floorY1 + 1, z + 1, Material.AIR); // 1x2 so you can step onto the ladder
        chunk.setLadder(x, floorY2 + 1, floorY1 + 1, z, BlockFace.EAST); // faces east, backs onto x-1
        chunk.setBlock(x + 1, floorY1 + 1, z, Material.IRON_BARS); // iron-bar rail round the hole up top
        chunk.setBlock(x + 1, floorY1 + 1, z + 1, Material.IRON_BARS);
        chunk.setBlock(x, floorY1 + 1, z - 1, Material.IRON_BARS);
        chunk.setBlock(x, floorY1 + 1, z + 2, Material.IRON_BARS);
        // a signpost by the shaft
        chunk.setBlock(x - 2, floorY1, z, PILLAR);
        chunk.setSignPost(x - 2, floorY1 + 1, z, Material.OAK_SIGN, BlockFace.EAST,
                new String[] { "SUB-LEVEL", "v  v  v" });
    }

    /** The entrance chunk as a tall sealed LOBBY: full walls + decor, the surface-shaft ladder + hatch, and
     *  the ONLY ways into the vault interior beyond — a grand part-open blast door and a glass-walled security
     *  booth you route through (in one side, out the other). */
    static void generateLobby(CityWorldGenerator generator, SupportBlocks chunk, Odds odds, int bottom, int top, int surfaceY, int num,
            boolean[] wall) {
        int floorY = floorY(bottom), ceilY = lobbyCeilingY(bottom, top);
        chunk.setLayer(floorY, FLOOR);
        chunk.setLayer(ceilY, CEIL);
        chunk.setBlocks(0, 16, floorY + 1, ceilY, 0, 16, Material.AIR);

        // full perimeter walls — the doors are the only way through
        chunk.setBlocks(0, 16, floorY + 1, ceilY, 0, 1, WALL);
        chunk.setBlocks(0, 16, floorY + 1, ceilY, 15, 16, WALL);
        chunk.setBlocks(0, 1, floorY + 1, ceilY, 0, 16, WALL);
        chunk.setBlocks(15, 16, floorY + 1, ceilY, 0, 16, WALL);

        surfaceShaft(chunk, floorY, ceilY, surfaceY);

        int side = doorSide(wall);
        decorateLobby(generator, odds, chunk, floorY, ceilY, side);
        bigVaultDoor(chunk, floorY, ceilY, side);
        securityRoom(chunk, floorY, ceilY, side);
        // "VAULT <num>" wall signs flanking the doorway (on the hazard jambs' outer columns), replacing
        // the old free-standing signpost that stood in the middle of the room whatever wall the door used.
        // A wall sign FACES away from the block it hangs on, so to hang on the door wall it must face
        // INTO the room — the opposite of outwardFace (which points out through the wall).
        BlockFace intoRoom = outwardFace(side).getOppositeFace();
        chunk.setWallSign(mapX(side, 5, 1), floorY + 3, mapZ(side, 5, 1), intoRoom,
                "VAULT", Integer.toString(num));
        chunk.setWallSign(mapX(side, 10, 1), floorY + 3, mapZ(side, 10, 1), intoRoom,
                "VAULT", Integer.toString(num));
    }

    /** Industrial dressing (Fallout × Black-Mesa): iron pillars, a copper trim ring, a lit ceiling grid,
     *  hanging lanterns, a floor accent border — plus the props that make it read as a working lobby:
     *  a control console facing the door, a locker row along the back wall, and wall vents. */
    static void decorateLobby(CityWorldGenerator generator, Odds odds, SupportBlocks chunk, int floorY, int ceilY, int side) {
        for (int[] p : new int[][] { { 1, 1 }, { 14, 1 }, { 1, 14 }, { 14, 14 } }) // corner pillars only —
            chunk.setBlocks(p[0], floorY + 1, ceilY, p[1], PILLAR); // mid-wall ones stood in the doorway
        chunk.setBlocks(1, 15, ceilY - 1, ceilY, 1, 2, Material.CUT_COPPER); // copper trim ring under the ceiling
        chunk.setBlocks(1, 15, ceilY - 1, ceilY, 14, 15, Material.CUT_COPPER);
        chunk.setBlocks(1, 2, ceilY - 1, ceilY, 1, 15, Material.CUT_COPPER);
        chunk.setBlocks(14, 15, ceilY - 1, ceilY, 1, 15, Material.CUT_COPPER);
        for (int x = 3; x < 15; x += 4)
            for (int z = 3; z < 15; z += 4)
                chunk.setBlock(x, ceilY, z, BRIGHT_LIGHT); // lit ceiling grid
        for (int[] p : new int[][] { { 3, 3 }, { 12, 3 }, { 3, 12 }, { 12, 12 } })
            chunk.setHangingLantern(p[0], ceilY - 2, p[1], Material.LANTERN);
        chunk.setBlocks(1, 15, floorY, floorY + 1, 1, 2, Material.GRAY_CONCRETE); // floor accent border
        chunk.setBlocks(1, 15, floorY, floorY + 1, 14, 15, Material.GRAY_CONCRETE);
        chunk.setBlocks(1, 2, floorY, floorY + 1, 1, 15, Material.GRAY_CONCRETE);
        chunk.setBlocks(14, 15, floorY, floorY + 1, 1, 15, Material.GRAY_CONCRETE);

        // an overseer's control console facing the big door across the room: iron bank, quartz worktop
        for (int a = 6; a <= 9; a++) {
            setAt(chunk, side, a, floorY + 1, 8, Material.IRON_BLOCK);
            setAt(chunk, side, a, floorY + 2, 8, Material.SMOOTH_QUARTZ_SLAB);
        }
        // a locker row along the back wall: barrels (some double-stacked) and a work anvil
        for (int a = 3; a <= 6; a++) {
            setAt(chunk, side, a, floorY + 1, 13, Material.BARREL);
            if ((a & 1) == 1)
                setAt(chunk, side, a, floorY + 2, 13, Material.BARREL);
        }
        setAt(chunk, side, 7, floorY + 1, 13, Material.ANVIL);
        // air-system vents let into the flanking walls, high and low
        for (int along : new int[] { 0, 15 })
            for (int dp : new int[] { 6, 10 })
                setAt(chunk, side, along, ceilY - 2, dp, Material.EXPOSED_COPPER_GRATE);
    }

    /** A ladder up the lobby's north wall to a surface hatch, with a SOLID concrete backing column the whole
     *  way (so caves the shaft passes through can't leave a ladderless gap) and reaching this column's own
     *  surface height (not another column's, which left it short). */
    static void surfaceShaft(SupportBlocks chunk, int floorY, int ceilY, int surfaceY) {
        int hutFloor = groundedHutFloor(chunk, surfaceY);
        chunk.setBlocks(2, ceilY, hutFloor + 4, 0, WALL); // solid backing all the way up (incl. the hut ladder)
        chunk.setBlocks(2, ceilY, hutFloor + 2, 1, Material.AIR); // the climb slot
        chunk.setBlocks(2, ceilY, hutFloor + 2, 2, Material.AIR); // headroom beside the ladder
        chunk.setLadder(2, floorY + 1, hutFloor + 2, 1, BlockFace.SOUTH); // up to the hut floor
        surfaceHut(chunk, hutFloor);
    }

    /**
     * The hut floor at the REAL surface: scan UP from below the cached terrain height for the first
     * 2-tall air gap at the door-exit column. {@code blockYs.getBlockY} is the base terrain height
     * and the old {@code +3} fudge overshot it on slopes, leaving the hut on a concrete stalk with
     * its door metres in the air. Scanning up (not down) means a tree canopy over the column can't
     * fool it — only a trunk planted exactly on the column could, which is rare and self-heals a
     * block or two high rather than a whole hut high.
     */
    static int groundedHutFloor(SupportBlocks chunk, int surfaceY) {
        for (int y = Math.max(surfaceY - 8, 1); y < surfaceY + 24; y++)
            if (chunk.isEmpty(2, y, 4) && chunk.isEmpty(2, y + 1, 4))
                return y - 1; // the top solid block: the door base sits level with it
        return surfaceY + 3; // sealed column (shouldn't happen) — the old approximation
    }

    /** A small concrete hut on the surface over the shaft, with an iron door (a button each side) at ground
     *  level — a proper little vault entrance building instead of a hatch poking out of the hillside. */
    static void surfaceHut(SupportBlocks chunk, int hutFloor) {
        // 3x3 footprint (x1..3, z1..3): the ladder emerges at (2,1), you step south and out the door at (2,3)
        chunk.setBlocks(1, 4, hutFloor, hutFloor + 1, 1, 4, WALL); // floor pad
        chunk.setBlocks(1, 4, hutFloor + 1, hutFloor + 4, 1, 4, WALL); // fill the box...
        chunk.setBlocks(2, 3, hutFloor + 1, hutFloor + 4, 1, 3, Material.AIR); // ...then hollow the interior
        chunk.setBlocks(1, 4, hutFloor + 4, hutFloor + 5, 1, 4, WALL); // roof
        // foundation skirt so the hut plints into the slope instead of floating on the downhill side
        chunk.setBlocks(1, 4, hutFloor - 5, hutFloor, 1, 2, WALL);
        chunk.setBlocks(1, 4, hutFloor - 5, hutFloor, 3, 4, WALL);
        chunk.setBlocks(1, 2, hutFloor - 5, hutFloor, 1, 4, WALL);
        chunk.setBlocks(3, 4, hutFloor - 5, hutFloor, 1, 4, WALL);
        chunk.setBlocks(2, hutFloor - 5, hutFloor + 3, 1, Material.AIR); // keep the ladder column open (skirt + hut)
        chunk.setBlocks(2, hutFloor + 1, hutFloor + 4, 4, Material.AIR); // clear a step outside the door (uphill dirt)
        chunk.setLadder(2, hutFloor, hutFloor + 2, 1, BlockFace.SOUTH); // a couple more rungs into the hut
        chunk.setBlocks(2, hutFloor + 1, hutFloor + 3, 3, Material.AIR); // door opening
        chunk.setDoor(2, hutFloor + 1, 3, Material.IRON_DOOR_BLOCK, BlockFace.SOUTH);
        chunk.setWallButton(2, hutFloor + 1, 2, Material.STONE_BUTTON, BlockFace.WEST); // inside opener (east wall)
        chunk.setWallButton(3, hutFloor + 1, 4, Material.STONE_BUTTON, BlockFace.SOUTH); // outside opener (SE wall)
    }

    /** Choose which wall the doors go in — a side facing the vault interior (a vault neighbour), if any. */
    static int doorSide(boolean[] wall) { // wall = {N, S, E, W}, true = faces rock
        if (!wall[1])
            return 1; // south
        if (!wall[2])
            return 2; // east
        if (!wall[0])
            return 0; // north
        if (!wall[3])
            return 3; // west
        return 1; // isolated vault: south fallback
    }

    /**
     * The Fallout cog door filling the {@code side} wall: a giant toothed steel gear — gray plate body,
     * copper cross-spokes and hub, an iron rim with eight gear teeth — with a hazard-striped doorway
     * "rolled open" through the bottom and grate-and-chain door machinery at the ceiling above it.
     *
     * <p>Everything is centred on {@code along = 7.5}, the seam between columns 7 and 8 — an
     * even-width design, because the corridor beyond is the 2-wide 7/8 pair: the old odd-width door
     * was centred on 8 and sat half a block off it.
     */
    static void bigVaultDoor(SupportBlocks chunk, int floorY, int ceilY, int side) {
        boolean zWall = side == 0 || side == 1;
        int fc = side == 1 || side == 2 ? 15 : 0; // S/E wall at 15, N/W at 0
        double cy = floorY + 5.5; // disc centre sits between the hub rows

        for (int a = 2; a <= 13; a++)
            for (int y = floorY + 1; y <= floorY + 10 && y < ceilY; y++) {
                double dx = a - 7.5, dy = y - cy;
                double d = Math.hypot(dx, dy);
                Material m = null;
                if (d < 1.5)
                    m = Material.CUT_COPPER; // hub
                else if (d < 3.5)
                    // plate body, with a copper cross-and-X of spokes radiating from the hub
                    m = Math.min(Math.abs(dx), Math.abs(dy)) < 0.6
                            || Math.abs(Math.abs(dx) - Math.abs(dy)) < 0.8 ? Material.CUT_COPPER : CEIL;
                else if (d < 4.5)
                    m = Material.IRON_BLOCK; // rim ring
                else if (d < 5.6 && nearToothAngle(dx, dy))
                    m = Material.IRON_BLOCK; // gear teeth, every 45 degrees
                if (m != null)
                    putWall(chunk, zWall, a, y, fc, m);
            }

        // the doorway rolled through the bottom of the gear — exactly the corridor's 2-wide 7/8 pair
        for (int a = 7; a <= 8; a++)
            for (int dy = 1; dy <= 4; dy++)
                putWall(chunk, zWall, a, floorY + dy, fc, Material.AIR);
        // hazard-striped jambs and lintel around it
        for (int dy = 1; dy <= 5; dy++) {
            putWall(chunk, zWall, 6, floorY + dy, fc,
                    (dy & 1) == 0 ? Material.BLACK_CONCRETE : Material.YELLOW_CONCRETE);
            putWall(chunk, zWall, 9, floorY + dy, fc,
                    (dy & 1) == 0 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE);
        }
        for (int a = 7; a <= 8; a++)
            putWall(chunk, zWall, a, floorY + 5, fc, // parity chosen so the whole lintel row alternates
                    (a & 1) == 1 ? Material.BLACK_CONCRETE : Material.YELLOW_CONCRETE);
        // a striped threshold strip on the floor in front of the doorway
        for (int a = 6; a <= 9; a++)
            for (int dp = 1; dp <= 2; dp++)
                setAt(chunk, side, a, floorY, dp,
                        ((a + dp) & 1) == 0 ? Material.YELLOW_CONCRETE : Material.BLACK_CONCRETE);
        // door machinery: a copper-grate winch housing across the ceiling over the gear, with chain
        // cables dropping toward the rim
        for (int a : new int[] { 5, 6, 9, 10 }) // two housings flanking the gear's top tooth
            putWall(chunk, zWall, a, ceilY - 1, fc, Material.EXPOSED_COPPER_GRATE);
        for (int along : new int[] { 5, 10 })
            for (int y = ceilY - 2; y >= floorY + 8; y--)
                setAt(chunk, side, along, y, 1, Material.IRON_CHAIN);
    }

    /** True within ~12 degrees of a 45-degree spoke angle — the eight gear-teeth directions. */
    private static boolean nearToothAngle(double dx, double dy) {
        double deg = Math.toDegrees(Math.atan2(dy, dx));
        double t = Math.abs(((deg % 45) + 45) % 45);
        return t < 12 || t > 33;
    }

    /** A glass-walled security booth in the corner of the door wall: you enter it from the lobby and exit the
     *  far side into the vault interior — a "secret" way in that's watched over through the windows. */
    static void securityRoom(SupportBlocks chunk, int floorY, int ceilY, int side) {
        int roomTop = Math.min(floorY + 4, ceilY - 1);
        // roof over the booth footprint (along 12..15, depth 0..4 — clear of the big door, which reaches x=11)
        for (int a = 12; a <= 15; a++)
            for (int dp = 0; dp <= 4; dp++)
                setAt(chunk, side, a, roomTop, dp, CEIL);
        // glass dividers facing the lobby: the depth=4 wall (along 12..15) and the along=12 wall (depth 0..4)
        for (int a = 12; a <= 15; a++)
            for (int y = floorY + 1; y <= roomTop; y++)
                setAt(chunk, side, a, y, 4, y >= floorY + 2 ? Material.GLASS : WALL);
        for (int dp = 0; dp <= 4; dp++)
            for (int y = floorY + 1; y <= roomTop; y++)
                setAt(chunk, side, 12, y, dp, y >= floorY + 2 ? Material.GLASS : WALL);
        // entry door from the lobby (depth=4 divider) + exit door to the interior (depth=0 perimeter wall)
        doorAt(chunk, side, 13, floorY, 4);
        doorAt(chunk, side, 13, floorY, 0);
        setAt(chunk, side, 13, roomTop, 2, BRIGHT_LIGHT); // a light inside the booth
    }

    // --- wall-plane / booth coordinate mappers -------------------------------------------------

    /** Place at a wall-plane cell: {@code zWall} means the wall runs along X at fixed z={@code fc}. */
    private static void putWall(SupportBlocks chunk, boolean zWall, int along, int y, int fc, Material m) {
        if (zWall)
            chunk.setBlock(along, y, fc, m);
        else
            chunk.setBlock(fc, y, along, m);
    }

    private static void setAt(SupportBlocks chunk, int side, int along, int y, int depth, Material m) {
        chunk.setBlock(mapX(side, along, depth), y, mapZ(side, along, depth), m);
    }

    private static void doorAt(SupportBlocks chunk, int side, int along, int floorY, int depth) {
        chunk.setDoor(mapX(side, along, depth), floorY + 1, mapZ(side, along, depth), Material.OAK_DOOR,
                outwardFace(side));
    }

    /** Map (along the wall, depth into the lobby from the door wall) to local X for the given door side. */
    private static int mapX(int side, int along, int depth) {
        return switch (side) {
        case 2 -> 15 - depth; // east wall
        case 3 -> depth; // west wall
        default -> along; // N/S walls run along X
        };
    }

    private static int mapZ(int side, int along, int depth) {
        return switch (side) {
        case 1 -> 15 - depth; // south wall
        case 0 -> depth; // north wall
        default -> along; // E/W walls run along Z
        };
    }

    private static BlockFace outwardFace(int side) {
        return switch (side) {
        case 0 -> BlockFace.NORTH;
        case 2 -> BlockFace.EAST;
        case 3 -> BlockFace.WEST;
        default -> BlockFace.SOUTH;
        };
    }
}
