package me.daddychurchill.CityWorld.Support;

import java.util.Stack;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelAccessor;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.compat.Block;
import me.daddychurchill.CityWorld.compat.Material;

public final class WorldBlocks extends SupportBlocks {

	// ====================
	// WARNING: the x,z coordinates in this variant of SupportSection are world
	// absolute (unlike init and real sections)
	// ====================

	private final Odds odds;
	private final int farthestFall;
	/**
	 * A world made with 8.2 or later: what becomes of each block a blast throws up goes by that block's own place and
	 * not by the next throw of {@link #odds}. A blast reaches into the chunks beside its own, so how many blocks it
	 * finds depends on which of them is furnished yet; a throw a block moved every later blast of the chunk, and one
	 * seed gave the same ruin other holes from run to run.
	 */
	private final boolean byPlace;
	private final long worldSeed;
	private final CityWorldGenerator plan;
	/** The chunk being drawn, or null for a caller that draws in a world that is finished. */
	private final ChunkPos home;
	/** The cells the hole being made has opened, for {@link #drain}. */
	private final java.util.List<int[]> opened = new java.util.ArrayList<>();
	private final java.util.Map<Long, Boolean> leftAlone = new java.util.HashMap<>();

	public WorldBlocks(CityWorldGenerator generator, LevelAccessor world, Odds odds) {
		this(generator, world, odds, null);
	}

	public WorldBlocks(CityWorldGenerator generator, LevelAccessor world, Odds odds, ChunkPos home) {
		super(generator, world);
		this.plan = generator;
		this.home = home;

		this.odds = odds;
		this.farthestFall = generator.streetLevel - 6; // just a bit more
		this.byPlace = generator.flatWalls;
		this.worldSeed = generator.getWorldSeed();
	}

	@Override
	public int clampXZ(int value) {
		return value;
	}

	@Override
	public Block getActualBlock(int x, int y, int z) {
		return new Block(world, x, y, z);
	}

	/**
	 * Whether the chunk containing world-absolute {@code (x, z)} is reachable through the current
	 * level. During worldgen decoration {@code world} is a {@code WorldGenRegion}, which only permits
	 * access to a bounded ring of chunks around the one being decorated — reading or writing outside it
	 * throws {@code "Requested chunk unavailable during world generation"} (top risk #2). Demolition
	 * writes at absolute coords and its debris sphere/sprinkle reaches ~10 blocks out, so a blast near a
	 * chunk edge (a placed schematic building being decayed is the case that first bit) can cross into
	 * an unavailable neighbour. Everything demolition-side guards on this and simply skips what it can't
	 * reach — the neighbour decays its own slice when its turn comes, exactly as {@code RealBlocks}
	 * refusing to cross its edge already relies on.
	 */
	private boolean canReach(int x, int z) {
		return world.hasChunk(x >> 4, z >> 4);
	}

	/**
	 * Whether a hole made from the chunk being drawn stops at this other chunk (8.2): one with a tank in it
	 * ({@code PlatLot.isRuinedAlone}). A tank is filled up to its breaks once its own chunk has ruined it, and chunks are
	 * drawn in any order: a hole that a neighbour made in it afterwards would leave the liquid standing in the gap.
	 */
	private boolean isLeftToItself(int chunkX, int chunkZ) {
		if (!byPlace || home == null || chunkX == home.x() && chunkZ == home.z())
			return false;
		if (Math.abs(chunkX - home.x()) > 1 || Math.abs(chunkZ - home.z()) > 1)
			return false; // (out of reach of writing anyway; its district may not even be planned)
		return leftAlone.computeIfAbsent(ChunkPos.pack(chunkX, chunkZ), k -> {
			var lot = plan.getPlatMap(chunkX, chunkZ).getMapLot(chunkX, chunkZ);
			return lot != null && lot.isRuinedAlone();
		});
	}

	@Override
	public boolean isSurroundedByEmpty(int x, int y, int z) {
		return isEmpty(x - 1, y, z) && isEmpty(x + 1, y, z) && isEmpty(x, y, z - 1) && isEmpty(x, y, z + 1);
	}

	@Override
	public boolean isByWater(int x, int y, int z) {
		return isWater(x - 1, y, z) || isWater(x + 1, y, z) || isWater(x, y, z - 1) || isWater(x, y, z + 1);
	}

	public void destroyWithin(int x1, int x2, int y1, int y2, int z1, int z2, boolean withFire, double fireOdds,
			double intensity) {
		destroyWithin(x1, x2, y1, y2, z1, z2, withFire, fireOdds, intensity, 1.0);
	}

	/** As above, with only a {@code share} of the holes, each as big as ever: for what is far thinner than a building. */
	public void destroyWithin(int x1, int x2, int y1, int y2, int z1, int z2, boolean withFire, double fireOdds,
			double intensity, double share) {
		// intensity scales BOTH how many blast spheres (density) and how big each one is (severity)
		int count = Math.max(1, (int) Math.round((y2 - y1) / (double) DataContext.FloorHeight * intensity * share));

		// now destroy it
		while (count > 0) {

			// find a place
			int cx = getBlockX(odds.getRandomInt(x2 - x1) + x1);
			int cz = getBlockZ(odds.getRandomInt(z2 - z1) + z1);
			int cy = odds.getRandomInt(Math.max(1, y2 - y1)) + y1;
			int radius = Math.max(1, (int) Math.round((odds.getRandomInt(3) + 3) * intensity));

			// make it go away
			destroyArea(cx, cy, cz, radius, withFire, fireOdds);

			// done with this round
			count--;
		}
	}

	public void destroyArea(int x, int y, int z, int radius, boolean withFire, double fireOdds) {

		// debris
		Stack<debrisItem> debris = new Stack<>();

		// clear out the space
		opened.clear();
		desperseSphere(x, y, z, radius, debris);
		drain();

		// now sprinkle blocks around
		sprinkleDebris(x, y, z, radius, debris, withFire, fireOdds);
	}

	private static class debrisItem {
		final Material oldMaterial;
		final int x, y, z;

		debrisItem(Block block, int x, int y, int z) {
			oldMaterial = block.getType();
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	private void disperseLine(int x1, int x2, int y, int z1, int z2, Stack<debrisItem> debris) {
		for (int x = x1; x < x2; x++) {
			for (int z = z1; z < z2; z++) {
				if (!canReach(x, z))
					continue; // outside the writable region — leave it to the chunk that owns it
				if (isLeftToItself(x >> 4, z >> 4))
					continue;
				Block block = getActualBlock(x, y, z);
				if (!block.isEmpty()) {
					if (!isNonstackableBlock(block))
						debris.push(new debrisItem(block, x, y, z));
					block.setType(Material.AIR);
					if (byPlace)
						opened.add(new int[] { x, y, z });
				}
			}
		}
	}

	/**
	 * Lets what a tank or a vat held run out of the hole just made in it (8.2), down to the hole: it stood in the gap as if
	 * the wall were still there (a factory's vats and, until they were filled after their ruin, the silos). A pack's
	 * chemicals wherever they are; water and lava only over the street and in the chunk being drawn, never a river's.
	 */
	private void drain() {
		java.util.ArrayDeque<int[]> todo = new java.util.ArrayDeque<>();
		for (int[] at : opened)
			for (int side = 0; side < 5; side++) {
				int x = at[0] + (side == 0 ? 1 : side == 1 ? -1 : 0), y = at[1] + (side == 4 ? 1 : 0),
						z = at[2] + (side == 2 ? 1 : side == 3 ? -1 : 0), floor = y;
				if (!isHeld(x, y, z))
					continue;
				getActualBlock(x, y, z).setType(Material.AIR);
				todo.add(new int[] { x, y, z });
				while (!todo.isEmpty()) {
					int[] wet = todo.poll();
					for (int way = 0; way < 6; way++) {
						int nx = wet[0] + (way == 0 ? 1 : way == 1 ? -1 : 0), ny = wet[1] + (way == 4 ? 1 : way == 5 ? -1 : 0),
								nz = wet[2] + (way == 2 ? 1 : way == 3 ? -1 : 0);
						if (ny >= floor && isHeld(nx, ny, nz)) {
							getActualBlock(nx, ny, nz).setType(Material.AIR);
							todo.add(new int[] { nx, ny, nz });
						}
					}
				}
			}
	}

	/** Whether a tank's or a vat's liquid is here, in reach of writing. */
	private boolean isHeld(int x, int y, int z) {
		if (home == null || Math.abs((x >> 4) - home.x()) > 1 || Math.abs((z >> 4) - home.z()) > 1 || !canReach(x, z))
			return false;
		var state = getActualBlock(x, y, z).getBlockData();
		if (!(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock))
			return false;
		return state.is(MaterialTags.BUILD_CHEMICAL_FLUIDS)
				|| y > plan.streetLevel + 1 && x >> 4 == home.x() && z >> 4 == home.z();
	}

	private void disperseCircle(int cx, int cz, int r, int y, Stack<debrisItem> debris) {

		// Ref: Notes/BCircle.PDF
		int x = r;
		int z = 0;
		int xChange = 1 - 2 * r;
		int zChange = 1;
		int rError = 0;

		while (x >= z) {

			disperseLine(cx - x - 1, cx - x, y, cz - z - 1, cz + z + 1, debris); // point in octant 5
			disperseLine(cx - z - 1, cx - z, y, cz - x - 1, cz + x + 1, debris); // point in octant 6
			disperseLine(cx + z, cx + z + 1, y, cz - x - 1, cz + x + 1, debris); // point in octant 7
			disperseLine(cx + x, cx + x + 1, y, cz - z - 1, cz + z + 1, debris); // point in octant 8

			z++;
			rError += zChange;
			zChange += 2;
			if (2 * rError + xChange > 0) {
				x--;
				rError += xChange;
				xChange += 2;
			}
		}
	}

	// TODO while is approximates a sphere it isn't really a good one
	private void desperseSphere(int cx, int cy, int cz, int r, Stack<debrisItem> debris) {
		// for each slice of the sphere
		for (int r1 = 1; r1 < r; r1++) {
			disperseCircle(cx, cz, r - r1, cy + r1, debris);
			disperseCircle(cx, cz, r - r1, cy - r1, debris);
		}
		disperseCircle(cx, cz, r, cy, debris);
	}

	private void sprinkleDebris(int cx, int cy, int cz, int radius, Stack<debrisItem> debris, boolean withFire,
			double fireOdds) {

		// calculate a few things
		int r2 = radius * 2;
		int r4 = r2 * 2;
		int x1 = cx - r2;
		int z1 = cz - r2;

		// while there is still something left to do
		while (!debris.empty()) {

			// grab the next one
			debrisItem item = debris.pop();
			Odds odds = byPlace
					? new Odds(me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(worldSeed, 0x646562726973L, item.x, item.y, item.z))
					: this.odds;

			// do this one?
			if (odds.playOdds(Odds.oddsLikely)) {

				// where do we drop it?
				int x = x1 + odds.getRandomInt(r4);
				int z = z1 + odds.getRandomInt(r4);
				if (!canReach(x, z))
					continue; // debris that would land outside the writable region is dropped
				int y = findLastEmptyBelow(x, cy, z, farthestFall);

				// not too far?
				// TODO: I think this is a bit wrong. For example we should be removing/ignoring
				// non-stackable blocks as we search for a resting point
				if (y >= farthestFall) {

					// look out for invalid blocks
					Block block = getActualBlock(x, y - 1, z);

					// find the bottom of the pool
					if (block.isLiquid()) {
						do {
							y--;
							block = getActualBlock(x, y - 1, z);
						} while (block.isLiquid());

						// partial height blocks?
					} else if (isNonstackableBlock(block)) {
						block.setType(item.oldMaterial);

						// other blocks?
					} else {
						boolean done = false;
						if (withFire && odds.playOdds(fireOdds) && y > 1) {
							if (!isEmpty(x, y - 1, z)) {
								setBlock(x, y - 1, z, Material.NETHERRACK);
								setBlock(x, y, z, Material.FIRE);
								done = true;
							}
						}

						if (!done)
							setBlock(x, y, z, item.oldMaterial);
					}
				}
			}
		}
	}
}
