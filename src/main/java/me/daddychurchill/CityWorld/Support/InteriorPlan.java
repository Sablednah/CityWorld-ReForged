package me.daddychurchill.CityWorld.Support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The inside of a building CityWorld did not draw: finds the storeys of a schematic that came as a shell, how one gets
 * from each to the next, and where furniture can stand without shutting anything off (8.2; the owner, 2026-12-30: "ones
 * like the great pagoda which has no interior: is it possible to run an interior pass on a schematic that marked itself
 * as empty in the sidecar? or maybe as interior type to use instead?"). {@code Clipboard/SchematicInterior} draws it.
 *
 * <p>Works on the build as it will stand (turned and mirrored), in its own coordinates: a pure function of what is in
 * each cell and a seed, so every chunk of the build reads the same plan. No Minecraft class is used here.
 */
public final class InteriorPlan {

	/** What is in a cell: nothing, a full block, something else in the way (a fence, a pane, glass, a bed), a door, a
	 *  ladder, something walked through (a carpet, a sign), something stepped up on (stairs, a slab), a slab in the
	 *  lower half of its cell. */
	public static final byte AIR = 0, FULL = 1, PART = 2, DOOR = 3, CLIMB = 4, THIN = 5, STEP = 6, LOW = 7;

	/** Sides as {@link FloorGrid} has them: north, south, west, east. */
	public static final int[] DX = { 0, 0, -1, 1 }, DZ = { -1, 1, 0, 0 };

	/** The least floor that is a room worth furnishing, and the most a flight climbs. */
	private static final int LEAST = 20, TALLEST = 14;

	/** One room of one storey: floor that is joined up, under a roof, with walls round most of it. */
	public final class Storey {
		/** The storey's number, from 0 on the ground; rooms of one level share it. {@code y}: where one's feet are. */
		public int number;
		public final int y;
		/** Its floor; what of it is to be walked and kept clear; what something stands on. */
		public final boolean[] floor = new boolean[w * l], keep = new boolean[w * l], taken = new boolean[w * l];
		public int cells, x1 = w, x2 = -1, z1 = l, z2 = -1;

		Storey(int y) {
			this.y = y;
		}

		public boolean has(int x, int z) {
			return x >= 0 && x < w && z >= 0 && z < l && floor[x * l + z];
		}

		/** Whether a piece may stand here. */
		public boolean free(int x, int z) {
			return has(x, z) && !keep[x * l + z] && !taken[x * l + z] && at(x, y, z) == AIR && at(x, y + 1, z) == AIR;
		}

		public void take(int x, int z) {
			if (has(x, z))
				taken[x * l + z] = true;
		}

		public void keep(int x, int z) {
			if (has(x, z))
				keep[x * l + z] = true;
		}

		/** The first thing over a cell's head. */
		public int ceiling(int x, int z) {
			int c = y + 2;
			while (c < h && (at(x, c, z) == AIR || at(x, c, z) == THIN))
				c++;
			return c;
		}

		/** Whether a full block stands on this side of the cell, {@code tall} high. */
		public boolean wall(int x, int z, int side, int tall) {
			for (int i = 0; i < tall; i++)
				if (at(x + DX[side], y + i, z + DZ[side]) != FULL)
					return false;
			return true;
		}

		/** Whether every bit of floor nothing stands on is still joined up, with these cells taken too. */
		public boolean joined(int... more) {
			boolean[] shut = taken.clone();
			for (int c : more)
				shut[c] = true;
			int first = -1, left = 0;
			for (int c = 0; c < floor.length; c++)
				if (floor[c] && !shut[c]) {
					left++;
					if (first < 0 || keep[c] && !keep[first])
						first = c;
				}
			if (first < 0)
				return false;
			boolean[] seen = new boolean[floor.length];
			ArrayDeque<Integer> todo = new ArrayDeque<>();
			seen[first] = true;
			todo.add(first);
			int got = 0;
			while (!todo.isEmpty()) {
				int c = todo.poll(), x = c / l, z = c % l;
				got++;
				for (int d = 0; d < 4; d++)
					if (has(x + DX[d], z + DZ[d])) {
						int n = (x + DX[d]) * l + z + DZ[d];
						if (!shut[n] && !seen[n]) {
							seen[n] = true;
							todo.add(n);
						}
					}
			}
			return got == left;
		}

		/** Takes the cells if they are free and nothing is shut off by it. */
		public boolean stand(int... cells) {
			for (int c : cells)
				if (!free(c / l, c % l))
					return false;
			if (!joined(cells))
				return false;
			for (int c : cells)
				taken[c] = true;
			return true;
		}

		public int cell(int x, int z) {
			return x * l + z;
		}
	}

	/**
	 * A way up this plan cuts, where a storey had none: {@code wide} cells of stairs side by side from
	 * ({@code x, y, z}) toward {@code side}, {@code rise} of them, along the wall on side {@code wall}; or
	 * ({@code wide} 0) a ladder at that cell, on that wall.
	 */
	public record Flight(int x, int y, int z, int side, int wall, int wide, int rise) {
	}

	/** Three by three cells against the wall on {@code side}, all in one chunk: a room of the city's own kind. */
	public record Slot(Storey storey, int x, int z, int side) {
	}

	public final int w, h, l;
	private final byte[] what;
	/** Where the build's corner is in its chunk. */
	private final int offX, offZ;
	private final long seed;
	public final List<Storey> storeys = new ArrayList<>();
	public final List<Flight> flights = new ArrayList<>();
	/** Cells a flight's opening is cut through, and cells of the rail round it ({@code {x, y, z}}). */
	public final List<int[]> cut = new ArrayList<>(), rails = new ArrayList<>();
	/** Slabs in the lower half of their cells that are floor, and are to be whole: what stands on one stands in the air. */
	public final List<int[]> raised = new ArrayList<>();

	public InteriorPlan(int w, int h, int l, byte[] what, int offX, int offZ, long seed) {
		this.w = w;
		this.h = h;
		this.l = l;
		this.what = what;
		this.offX = offX;
		this.offZ = offZ;
		this.seed = seed;
		find();
		raise();
		keepWays();
		climb();
	}

	public byte at(int x, int y, int z) {
		return x < 0 || x >= w || y < 0 || y >= h || z < 0 || z >= l ? AIR : what[(y * l + z) * w + x];
	}

	private boolean clear(int x, int y, int z) {
		byte k = at(x, y, z);
		return k == AIR || k == THIN;
	}

	/** Whether one can stand here. */
	private boolean stands(int x, int y, int z) {
		return held(x, y, z) && clear(x, y, z) && clear(x, y + 1, z);
	}

	/** Under a roof, with something round most of it: at head height, or ({@code gallery}) a parapet will do. */
	private boolean indoors(int x, int y, int z, boolean gallery) {
		boolean roof = false;
		for (int i = y + 2; i < Math.min(h, y + 24) && !roof; i++)
			roof = !clear(x, i, z);
		if (!roof)
			return false;
		int walls = 0;
		for (int a = -1; a <= 1; a++)
			for (int b = -1; b <= 1; b++) {
				if (a == 0 && b == 0)
					continue;
				for (int i = 1; x + a * i >= 0 && x + a * i < w && z + b * i >= 0 && z + b * i < l; i++)
					if (!clear(x + a * i, y + 1, z + b * i) || gallery && !clear(x + a * i, y, z + b * i)) {
						walls++;
						break;
					}
			}
		return walls >= 5;
	}

	private void find() {
		for (int y = 1; y < h - 2; y++) {
			boolean[] in = new boolean[w * l], wide = new boolean[w * l], done = new boolean[w * l];
			int walled = 0, all = 0;
			for (int x = 0; x < w; x++)
				for (int z = 0; z < l; z++)
					if (stands(x, y, z)) {
						in[x * l + z] = indoors(x, y, z, false);
						wide[x * l + z] = in[x * l + z] || indoors(x, y, z, true);
						walled += in[x * l + z] ? 1 : 0;
						all += wide[x * l + z] ? 1 : 0;
					}
			// a storey with walls has a verandah round it, which is no room; one with only a parapet is all gallery
			if (walled * 3 < all)
				in = wide;
			for (int from = 0; from < in.length; from++) {
				if (!in[from] || done[from])
					continue;
				Storey s = new Storey(y);
				ArrayDeque<Integer> todo = new ArrayDeque<>();
				done[from] = true;
				todo.add(from);
				while (!todo.isEmpty()) {
					int c = todo.poll(), x = c / l, z = c % l;
					s.floor[c] = true;
					s.cells++;
					s.x1 = Math.min(s.x1, x);
					s.x2 = Math.max(s.x2, x);
					s.z1 = Math.min(s.z1, z);
					s.z2 = Math.max(s.z2, z);
					for (int d = 0; d < 4; d++) {
						int nx = x + DX[d], nz = z + DZ[d];
						if (nx >= 0 && nx < w && nz >= 0 && nz < l && in[nx * l + nz] && !done[nx * l + nz]) {
							done[nx * l + nz] = true;
							todo.add(nx * l + nz);
						}
					}
				}
				if (s.cells >= LEAST)
					storeys.add(s);
			}
		}
		// what is left between a roof and the storey over it, or under a ridge, is no storey
		int[] level = new int[h];
		for (Storey s : storeys)
			level[s.y] += s.cells;
		int most = 0;
		for (int cells : level)
			most = Math.max(most, cells);
		int least = most / 6;
		storeys.removeIf(s -> level[s.y] < least);
		int number = -1, last = -9;
		for (Storey s : storeys) {
			if (s.y - last >= 3) {
				number++;
				last = s.y;
			}
			s.number = number;
		}
	}

	/**
	 * Floors of half slabs are made whole (the owner, 2026-12-30: "its floors are half slabs so everything floats"), under
	 * what stands on them and into the corners too low to stand in as well. One beside something half a block lower
	 * still, the head of a stair or a way in, is the step up from it and stays.
	 */
	private void raise() {
		for (Storey s : storeys) {
			boolean[] seen = s.floor.clone();
			ArrayDeque<Integer> todo = new ArrayDeque<>();
			for (int c = 0; c < seen.length; c++)
				if (seen[c])
					todo.add(c);
			while (!todo.isEmpty()) {
				int c = todo.poll(), x = c / l, z = c % l;
				boolean step = false;
				for (int d = 0; d < 4; d++) {
					int nx = x + DX[d], nz = z + DZ[d], n = nx * l + nz;
					step |= lower(nx, s.y - 1, nz);
					if (at(nx, s.y - 1, nz) == LOW && !stands(nx, s.y, nz) && !seen[n]) { // (LOW: so within the build)
						seen[n] = true;
						todo.add(n);
					}
				}
				if (at(x, s.y - 1, z) != LOW)
					continue;
				if (step)
					s.keep(x, z);
				else
					raised.add(new int[] { x, s.y - 1, z });
			}
		}
		for (int[] c : raised)
			what[(c[1] * l + c[2]) * w + c[0]] = FULL;
	}

	/** Whether one walks here with one's feet on the bottom of this cell. */
	private boolean lower(int x, int y, int z) {
		return open(x, y, z) && clear(x, y + 2, z) && held(x, y, z) && at(x, y - 1, z) != LOW;
	}

	/** What is inside a door, an arch, the foot of a ladder or of a step is walked. */
	private void keepWays() {
		for (Storey s : storeys)
			for (int x = s.x1; x <= s.x2; x++)
				for (int z = s.z1; z <= s.z2; z++) {
					if (!s.has(x, z))
						continue;
					for (int d = 0; d < 4; d++) {
						int nx = x + DX[d], nz = z + DZ[d];
						if (s.has(nx, nz))
							continue;
						byte k = at(nx, s.y, nz);
						boolean arch = stands(nx, s.y, nz) || stands(nx, s.y + 1, nz) && clear(x, s.y + 2, z)
								|| stands(nx, s.y - 1, nz) && clear(nx, s.y + 1, nz);
						if (k == DOOR || k == CLIMB || arch)
							around(s, x, z, s.cells >= 80 ? 2 : 1);
					}
				}
	}

	private void around(Storey s, int x, int z, int far) {
		for (int a = -far; a <= far; a++)
			for (int b = -far; b <= far; b++)
				if (Math.abs(a) + Math.abs(b) <= far)
					s.keep(x + a, z + b);
	}

	// ---- from one storey to the next ----------------------------------------------------------------------

	private boolean[] reached() {
		boolean[] seen = new boolean[w * h * l];
		ArrayDeque<int[]> todo = new ArrayDeque<>();
		for (Storey s : storeys)
			if (s.number == 0)
				for (int c = 0; c < s.floor.length; c++)
					if (s.floor[c])
						go(seen, todo, c / l, s.y, c % l);
		while (!todo.isEmpty()) {
			int[] p = todo.poll();
			int x = p[0], y = p[1], z = p[2];
			if (at(x, y, z) == CLIMB || at(x, y - 1, z) == CLIMB)
				for (int d = -1; d <= 1; d += 2)
					if (open(x, y + d, z) && (at(x, y + d, z) == CLIMB || at(x, y + d - 1, z) == CLIMB || stands(x, y + d, z)))
						go(seen, todo, x, y + d, z);
			for (int d = 0; d < 4; d++)
				for (int up = -1; up <= 1; up++) {
					int nx = x + DX[d], ny = y + up, nz = z + DZ[d];
					if (up == 1 && !open(x, y + 1, z) || up == 1 && !clear(x, y + 2, z) || up == -1 && !clear(nx, ny + 2, nz))
						continue;
					if (open(nx, ny, nz) && (held(nx, ny, nz) || at(nx, ny, nz) == CLIMB))
						go(seen, todo, nx, ny, nz);
				}
		}
		return seen;
	}

	private void go(boolean[] seen, ArrayDeque<int[]> todo, int x, int y, int z) {
		if (x < 0 || x >= w || y < 0 || y >= h || z < 0 || z >= l || seen[(y * l + z) * w + x])
			return;
		seen[(y * l + z) * w + x] = true;
		todo.add(new int[] { x, y, z });
	}

	private boolean open(int x, int y, int z) {
		return passes(at(x, y, z)) && passes(at(x, y + 1, z));
	}

	private static boolean passes(byte k) {
		return k != FULL && k != PART && k != STEP && k != LOW;
	}

	private boolean held(int x, int y, int z) {
		byte below = at(x, y - 1, z);
		return below == FULL || below == STEP || below == LOW;
	}

	private void climb() {
		List<Storey> up = new ArrayList<>();
		boolean[] seen = reached();
		for (Storey t : storeys) {
			boolean got = t.number == 0;
			for (int c = 0; c < t.floor.length && !got; c++)
				got = t.floor[c] && seen[(t.y * l + c % l) * w + c / l];
			for (int i = up.size() - 1; i >= 0 && !got; i--)
				got = t.y - up.get(i).y >= 3 && t.y - up.get(i).y <= TALLEST && t.number == up.get(i).number + 1
						&& way(up.get(i), t);
			if (got)
				up.add(t);
		}
	}

	private boolean way(Storey s, Storey t) {
		int n = t.y - s.y;
		int[] best = null;
		double most = -1;
		for (int wide = Math.min(s.cells, t.cells) >= 150 ? 2 : 1; wide >= 1 && best == null; wide--)
			for (int x = s.x1; x <= s.x2; x++)
				for (int z = s.z1; z <= s.z2; z++)
					for (int d = 0; d < 4; d++)
						for (int k = 0; k < 2; k++) {
							int wall = d < 2 ? 2 + k : k;
							if (!fits(s, t, x, z, d, wall, wide, n))
								continue;
							double score = Math.min(5, away(s, x, z)) + Math.min(5, away(t, x + DX[d] * n, z + DZ[d] * n))
									+ tie(x, z, d) * 0.5;
							for (int i = 0; i < n; i++) // along a wall if there is one: a storey over it may be the narrower
								score += clear(x + DX[d] * i + DX[wall], s.y, z + DZ[d] * i + DZ[wall]) ? 0 : 6.0 / n;
							// started or ended in a corner, out of the room's way
							if (!s.has(x - 2 * DX[d], z - 2 * DZ[d]) || !t.has(x + (n + 2) * DX[d], z + (n + 2) * DZ[d]))
								score += 2;
							if (score > most) {
								most = score;
								best = new int[] { x, z, d, wall, wide };
							}
						}
		if (best != null) {
			build(s, t, best[0], best[1], best[2], best[3], best[4], n);
			return true;
		}
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				for (int side = 0; side < 4; side++) {
					if (!s.free(x, z) || !t.has(x, z) || t.taken[t.cell(x, z)] || !t.joined(t.cell(x, z)))
						continue;
					boolean ok = true;
					for (int y = s.y; y < t.y && ok; y++)
						ok = at(x + DX[side], y, z + DZ[side]) == FULL;
					if (!ok || !t.has(x - DX[side], z - DZ[side]))
						continue;
					flights.add(new Flight(x, s.y, z, side, side, 0, n));
					for (int y = s.y + 2; y < t.y; y++)
						if (!clear(x, y, z))
							cut.add(new int[] { x, y, z });
					around(s, x, z, 1);
					t.take(x, z);
					around(t, x, z, 1);
					return true;
				}
		return false;
	}

	/** How far the nearest kept floor is. */
	private double away(Storey s, int x, int z) {
		double near = 9;
		for (int c = 0; c < s.keep.length; c++)
			if (s.keep[c])
				near = Math.min(near, Math.hypot(c / l - x, c % l - z));
		return near;
	}

	/** The first step whose headroom goes through the floor over it. */
	private static int hole(int n) {
		return Math.max(0, n - 4);
	}

	private boolean fits(Storey s, Storey t, int x, int z, int d, int wall, int wide, int n) {
		int ix = -DX[wall], iz = -DZ[wall]; // into the room
		for (int j = 0; j < wide; j++) {
			int ax = x + ix * j, az = z + iz * j;
			if (!s.has(ax - DX[d], az - DZ[d]) || s.taken[s.cell(ax - DX[d], az - DZ[d])])
				return false;
			for (int i = 0; i < n; i++) {
				int cx = ax + DX[d] * i, cz = az + DZ[d] * i;
				if (!s.free(cx, cz))
					return false;
				if (i >= hole(n) && (!t.has(cx, cz) || t.taken[t.cell(cx, cz)] || t.keep[t.cell(cx, cz)]))
					return false;
				// nothing of the room below in the way of a head
				for (int y = s.y + i + 1; y <= Math.min(s.y + i + 3, s.ceiling(cx, cz) - 1); y++)
					if (at(cx, y, cz) != AIR)
						return false;
			}
			for (int i = n; i <= n + 1; i++)
				if (!t.has(ax + DX[d] * i, az + DZ[d] * i) || t.taken[t.cell(ax + DX[d] * i, az + DZ[d] * i)])
					return false;
		}
		int[] steps = new int[wide * n], gone = new int[wide * (n - hole(n)) + rail(t, x, z, d, wall, wide, n).size()];
		int a = 0, b = 0;
		for (int j = 0; j < wide; j++)
			for (int i = 0; i < n; i++) {
				int c = s.cell(x + ix * j + DX[d] * i, z + iz * j + DZ[d] * i);
				steps[a++] = c;
				if (i >= hole(n))
					gone[b++] = c;
			}
		for (int c : rail(t, x, z, d, wall, wide, n))
			gone[b++] = c;
		return s.joined(steps) && t.joined(gone);
	}

	/** Round the opening on the storey over it, but for where one steps off. */
	private List<Integer> rail(Storey t, int x, int z, int d, int wall, int wide, int n) {
		List<Integer> out = new ArrayList<>();
		int ix = -DX[wall], iz = -DZ[wall], from = hole(n);
		for (int i = from - 1; i < n; i++) {
			int cx = x + ix * wide + DX[d] * i, cz = z + iz * wide + DZ[d] * i;
			if (t.has(cx, cz) && !t.keep[t.cell(cx, cz)])
				out.add(t.cell(cx, cz));
		}
		for (int j = -1; j < wide; j++) { // (-1: toward the wall, where the room over this one is the wider)
			int cx = x + ix * j + DX[d] * (from - 1), cz = z + iz * j + DZ[d] * (from - 1);
			if (t.has(cx, cz) && !t.keep[t.cell(cx, cz)])
				out.add(t.cell(cx, cz));
		}
		for (int i = from; i < n; i++) {
			int cx = x - ix + DX[d] * i, cz = z - iz + DZ[d] * i;
			if (t.has(cx, cz) && !t.keep[t.cell(cx, cz)])
				out.add(t.cell(cx, cz));
		}
		return out;
	}

	private void build(Storey s, Storey t, int x, int z, int d, int wall, int wide, int n) {
		flights.add(new Flight(x, s.y, z, d, wall, wide, n));
		int ix = -DX[wall], iz = -DZ[wall];
		List<Integer> rail = rail(t, x, z, d, wall, wide, n);
		for (int j = 0; j < wide; j++) {
			for (int i = 0; i < n; i++) {
				int cx = x + ix * j + DX[d] * i, cz = z + iz * j + DZ[d] * i;
				s.take(cx, cz);
				if (i >= hole(n))
					t.take(cx, cz);
				for (int y = s.y + i; y < Math.min(t.y, s.y + i + 4); y++)
					if (y > s.y + i && !clear(cx, y, cz))
						cut.add(new int[] { cx, y, cz });
			}
			for (int i = -2; i < 0; i++)
				s.keep(x + ix * j + DX[d] * i, z + iz * j + DZ[d] * i);
			for (int i = n; i <= n + 1; i++)
				t.keep(x + ix * j + DX[d] * i, z + iz * j + DZ[d] * i);
		}
		for (int c : rail) {
			t.taken[c] = true;
			rails.add(new int[] { c / l, t.y, c % l });
		}
	}

	// ---- places for furniture -------------------------------------------------------------------------------

	private static long mix(long k) {
		k = (k ^ (k >>> 30)) * 0xBF58476D1CE4E5B9L;
		k = (k ^ (k >>> 27)) * 0x94D049BB133111EBL;
		return k ^ (k >>> 31);
	}

	/** A number in [0, 1) that belongs to a place of this build. */
	public double tie(int a, int b, int c) {
		return (mix(seed ^ (a * 7919L + b * 104729L + c * 1299709L)) >>> 11) * 0x1.0p-53;
	}

	/** Three by three rooms along the walls of a storey, a cell between each and the next, none shutting floor off. */
	public List<Slot> slots(Storey s) {
		List<Slot> out = new ArrayList<>();
		for (int side = 0; side < 4; side++)
			for (int a = s.x1; a <= s.x2 - 2; a++)
				for (int b = s.z1; b <= s.z2 - 2; b++) {
					if (Math.floorDiv(a + offX, 16) != Math.floorDiv(a + 2 + offX, 16)
							|| Math.floorDiv(b + offZ, 16) != Math.floorDiv(b + 2 + offZ, 16))
						continue;
					boolean ok = true;
					int[] cells = new int[9];
					for (int i = 0; i < 9 && ok; i++) {
						int x = a + i / 3, z = b + i % 3;
						cells[i] = s.cell(x, z);
						ok = s.free(x, z);
						boolean back = side == 0 ? i % 3 == 0 : side == 1 ? i % 3 == 2 : side == 2 ? i / 3 == 0 : i / 3 == 2;
						if (ok && back)
							ok = !clear(x + DX[side], s.y, z + DZ[side]) && !s.has(x + DX[side], z + DZ[side]);
					}
					for (int i = -1; i <= 3 && ok; i++) // the cell beside it along the wall, on both sides
						ok = side < 2 ? !took(s, a - 1, b + clamp(i)) && !took(s, a + 3, b + clamp(i))
								: !took(s, a + clamp(i), b - 1) && !took(s, a + clamp(i), b + 3);
					if (ok && s.stand(cells))
						out.add(new Slot(s, a, b, side));
				}
		return out;
	}

	private static int clamp(int i) {
		return Math.max(0, Math.min(2, i));
	}

	private boolean took(Storey s, int x, int z) {
		return s.has(x, z) && s.taken[s.cell(x, z)];
	}

	/** Where lamps hang over a storey: a grid from the middle of it, under a real ceiling and clear of the stairs. */
	public List<int[]> lamps(Storey s, int apart) {
		List<int[]> out = new ArrayList<>();
		int mx = (s.x1 + s.x2) / 2, mz = (s.z1 + s.z2) / 2;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++) {
				if (Math.floorMod(x - mx, apart) != 0 || Math.floorMod(z - mz, apart) != 0 || !s.has(x, z)
						|| took(s, x, z) && !s.free(x, z) && onFlight(s, x, z))
					continue;
				int c = s.ceiling(x, z);
				if (c - s.y >= 3 && at(x, c, z) == FULL && at(x, c - 1, z) == AIR && !cutAt(x, c, z))
					out.add(new int[] { x, c, z });
			}
		return out;
	}

	private boolean cutAt(int x, int y, int z) {
		for (int[] c : cut)
			if (c[0] == x && c[1] == y && c[2] == z)
				return true;
		return false;
	}

	private boolean onFlight(Storey s, int x, int z) {
		for (Flight f : flights)
			for (int i = 0; i < f.rise; i++)
				for (int j = 0; j < Math.max(1, f.wide); j++)
					if (x == f.x + DX[f.side] * i - DX[f.wall] * j && z == f.z + DZ[f.side] * i - DZ[f.wall] * j)
						return true;
		return false;
	}

	/** The corners of a storey: {@code {x, z, side, side}}, floor with a wall on two sides of it. */
	public List<int[]> corners(Storey s) {
		List<int[]> out = new ArrayList<>();
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				for (int a = 0; a < 2; a++)
					for (int b = 2; b < 4; b++)
						if (s.has(x, z) && s.wall(x, z, a, 3) && s.wall(x, z, b, 3))
							out.add(new int[] { x, z, a, b });
		return out;
	}
}
