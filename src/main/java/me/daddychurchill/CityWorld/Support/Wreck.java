package me.daddychurchill.CityWorld.Support;

import java.util.Arrays;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * What becomes of a thing that stands by itself when it is ruined (8.2, {@code decay.freestanding}): a silo, a storage
 * tank, a gasometer, a dome, a monument. Until then only the four levels at its foot were hit, or nothing was, and the
 * tank stood whole over a wrecked yard (owner, 2026-12-30: "weirdly intact silos on high decay levels - like the
 * footing is damaged - but not the container").
 *
 * <p>A building's floors hang together whatever is knocked out of them. A tank on four legs, or a column six wide, is
 * cut right through by one hole, so what no longer stands on anything comes down ({@link #bringDown}); and a tank is
 * filled after it is ruined, up to its lowest break ({@link #fill}): "build silo - decay - then fill up to breaks".
 */
public final class Wreck {

	/** The share of what comes down that lies about as rubble; the rest is gone, as with the holes themselves. */
	private static final double RUBBLE = 0.4;

	private Wreck() {
	}

	/** One above the highest level with anything in it, looking from {@code yTop} down; {@code y1} where all is empty. */
	public static int topOf(SupportBlocks chunk, int y1, int yTop) {
		for (int y = yTop; y >= y1; y--)
			for (int x = 0; x < 16; x++)
				for (int z = 0; z < 16; z++)
					if (!chunk.isEmpty(x, y, z))
						return y + 1;
		return y1;
	}

	/**
	 * Takes down whatever in this chunk between {@code y1} and {@code y2} no longer rests on anything, and leaves some of
	 * it lying below. {@code wide}: it goes on in the next chunk, so what reaches the edge may be held from there.
	 */
	public static void bringDown(CityWorldGenerator generator, SupportBlocks chunk, int y1, int y2, boolean wide) {
		int levels = y2 - y1;
		if (levels <= 0)
			return;
		boolean[] held = new boolean[levels * 256];
		int[] todo = new int[levels * 256];
		int n = 0;
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				boolean edge = wide && (x == 0 || x == 15 || z == 0 || z == 15);
				for (int y = 0; y < (edge ? levels : 1); y++)
					if (stands(chunk, x, y1 + y, z) && (y > 0 || edge || stands(chunk, x, y1 - 1, z))) {
						held[y * 256 + z * 16 + x] = true;
						todo[n++] = y * 256 + z * 16 + x;
					}
			}
		while (n > 0) {
			int at = todo[--n], x = at & 15, z = at >> 4 & 15, y = at >> 8;
			for (int side = 0; side < 6; side++) {
				int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0), nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0),
						ny = y + (side == 4 ? 1 : side == 5 ? -1 : 0);
				if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || ny < 0 || ny >= levels)
					continue;
				int next = ny * 256 + nz * 16 + nx;
				if (!held[next] && stands(chunk, nx, y1 + ny, nz)) {
					held[next] = true;
					todo[n++] = next;
				}
			}
		}
		Material[] fallen = new Material[levels * 256];
		for (int at = 0; at < fallen.length; at++) {
			int x = at & 15, z = at >> 4 & 15, y = y1 + (at >> 8);
			if (held[at] || !stands(chunk, x, y, z))
				continue;
			if (!chunk.isNonstackableBlock(x, y, z))
				fallen[at] = chunk.getActualBlock(x, y, z).getType();
			chunk.setBlock(x, y, z, Material.AIR);
		}
		for (int at = 0; at < fallen.length; at++) { // the lowest first, so that a heap is built from the bottom
			if (fallen[at] == null)
				continue;
			int y = y1 + (at >> 8);
			Odds odds = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x46414C4CL, chunk.getBlockX(at & 15), y,
					chunk.getBlockZ(at >> 4 & 15)));
			if (!odds.playOdds(RUBBLE))
				continue;
			int x = net.minecraft.util.Mth.clamp((at & 15) + odds.getRandomInt(5) - 2, 0, 15);
			int z = net.minecraft.util.Mth.clamp((at >> 4 & 15) + odds.getRandomInt(5) - 2, 0, 15);
			while (y > y1 - 8 && chunk.isEmpty(x, y - 1, z))
				y--;
			if (chunk.isEmpty(x, y, z) && chunk.isSturdyTop(x, y - 1, z))
				chunk.setBlock(x, y, z, fallen[at]);
		}
	}

	/**
	 * Fills a tank from {@code y1} up to below {@code y2}, a level at a time, and stops at the first level it would run out
	 * of: through a hole in the wall, or through the floor. The inside is what is open within {@code r} of the middle and
	 * whatever opens off that. Rubble in the tank stays where it lies. Returns the level it was filled to.
	 */
	public static int fill(SupportBlocks chunk, double cx, double cz, double r, int y1, int y2, Material material) {
		boolean[] in = new boolean[256];
		int[] cells = new int[256];
		for (int y = y1; y < y2; y++) {
			Arrays.fill(in, false);
			int n = 0;
			for (int x = 0; x < 16; x++)
				for (int z = 0; z < 16; z++)
					if (Math.hypot(x - cx, z - cz) <= r && open(chunk, x, y, z)) {
						in[z * 16 + x] = true;
						cells[n++] = z * 16 + x;
					}
			for (int i = 0; i < n; i++) {
				int x = cells[i] & 15, z = cells[i] >> 4;
				if (open(chunk, x, y - 1, z))
					return y;
				for (int side = 0; side < 4; side++) {
					int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0), nz = z + (side == 2 ? 1 : side == 3 ? -1 : 0);
					if (nx < 0 || nx > 15 || nz < 0 || nz > 15)
						return y;
					if (!in[nz * 16 + nx] && open(chunk, nx, y, nz)) {
						in[nz * 16 + nx] = true;
						cells[n++] = nz * 16 + nx;
					}
				}
			}
			for (int i = 0; i < n; i++)
				chunk.setBlock(cells[i] & 15, y, cells[i] >> 4, material);
		}
		return y2;
	}

	private static boolean open(SupportBlocks chunk, int x, int y, int z) {
		return chunk.isEmpty(x, y, z) || chunk.isType(x, y, z, Material.FIRE);
	}

	/** Something that can hold something up, or be held: not air, not a liquid. */
	private static boolean stands(SupportBlocks chunk, int x, int y, int z) {
		return !chunk.isEmpty(x, y, z) && !chunk.getActualBlock(x, y, z).isLiquid();
	}
}
