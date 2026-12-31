package me.daddychurchill.CityWorld.Support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import me.daddychurchill.CityWorld.Support.FlatPlan.Role;
import me.daddychurchill.CityWorld.Support.FlatPlan.Room;

/**
 * A floor that is one large home (8.2; a building kind's {@code cityworld:grand_flats}): the stairs come up to a landing
 * of their own, one front door leads off it, and behind it lies a great room with the kitchen, the bedrooms and the
 * bathrooms off it. The owner, 2026-12-30, of the Cyberpunk mod's executive apartments: "a bit cluttered - could do with
 * the same overhaul ... to make it more structured and understandable - but with bigger fancier apartments".
 *
 * <p>{@link FlatPlan} cuts a flat of up to ninety cells into rooms and gives them parts afterwards, which is well for
 * three or four rooms and not for eight: which rooms touch decides who has to walk through what. Here the floor is cut a
 * few hundred ways, each is given its parts the best way it can have them (who opens off whom, a bathroom of its own
 * for the best bedroom, one for visitors, a bedroom with windows ...) and the best of them is built. The answer is a
 * pure function of the {@link FlatPlan.Shape}: a caller keeps it for every floor of that shape, and a tower's homes lie
 * over each other as a real one's do.
 */
final class GrandPlan {

	private static final int TRIES = 400, MIN_HOME = 40, GREAT = 26;

	private final FlatPlan plan;
	private final FlatPlan.Shape shape;
	private final boolean[] window = new boolean[256];

	private GrandPlan(FlatPlan plan) {
		this.plan = plan;
		this.shape = plan.shape;
	}

	/** The plan of such a floor, or null where there are no one-ended stairs or no room for a home round them. */
	static FlatPlan of(FlatPlan.Shape shape) {
		if (shape.stairs() == null)
			return null;
		FlatPlan plan = new FlatPlan(shape);
		return new GrandPlan(plan).build() && plan.check().isEmpty() ? plan : null; // (never one with a fault: FlatPlan has it)
	}

	private boolean build() {
		Arrays.fill(plan.roomAt, -1);
		Arrays.fill(plan.unitAt, -1);
		for (int x = shape.x1(); x <= shape.x2(); x++)
			for (int z = shape.z1(); z <= shape.z2(); z++)
				if (plan.inside(x, z))
					plan.kind[x * 16 + z] = FlatPlan.ROOM;
		plan.partyWalls();
		if (!landing())
			return false;
		for (int c = 0; c < 256; c++)
			if (plan.kind[c] == FlatPlan.ROOM)
				for (int[] w : FlatPlan.WAYS) {
					int x = c / 16 + w[0], z = c % 16 + w[1];
					window[c] |= FlatPlan.in(x, z) && plan.kind[x * 16 + z] == FlatPlan.OUT;
				}
		// a landing that runs to the window can part the floor in two: then there are two homes, a door for each
		int homes = 0;
		boolean[] seen = new boolean[256];
		for (int c = 0; c < 256; c++) {
			if (plan.kind[c] != FlatPlan.ROOM || seen[c])
				continue;
			List<Integer> cells = flood(c, seen);
			if (cells.size() < MIN_HOME || !home(cells, homes)) {
				for (int k : cells)
					plan.kind[k] = FlatPlan.WALL;
				plan.solid += cells.size();
			} else
				homes++;
		}
		plan.units = homes;
		return homes > 0;
	}

	/** The stairwell, walled on three sides, and the landing before its mouth: to the wall where that is near, else two deep. */
	private boolean landing() {
		for (int a = 0; a <= 3; a++)
			for (int b = -4; b <= -1; b++) {
				int c = plan.cell(a, b);
				boolean ring = a == 0 || a == 3 || b == -4;
				if (ring && c >= 0 && shape.outer() != null && shape.outer()[c])
					continue;
				if (c < 0 || !plan.inside(c / 16, c % 16))
					return false;
				plan.kind[c] = ring ? FlatPlan.WALL : FlatPlan.HALL;
				plan.flight[c] = !ring;
			}
		int space = 0;
		while (space < 16 && plan.isRoom(plan.cell(0, space)) && plan.isRoom(plan.cell(1, space)) && plan.isRoom(plan.cell(2, space))
				&& plan.isRoom(plan.cell(3, space)))
			space++;
		if (space < 1)
			return false;
		int deep = space <= 5 ? space : 2;
		for (int b = 0; b < deep; b++) {
			plan.kind[plan.cell(1, b)] = plan.kind[plan.cell(2, b)] = FlatPlan.HALL;
			plan.kind[plan.cell(0, b)] = plan.kind[plan.cell(3, b)] = FlatPlan.WALL;
		}
		for (int a = 0; a <= 3; a++)
			if (plan.isRoom(plan.cell(a, deep)))
				plan.kind[plan.cell(a, deep)] = FlatPlan.WALL;
		plan.lobbyAt = plan.cell(1, Math.min(1, deep - 1));
		plan.lamps.add(plan.lobbyAt);
		return true;
	}

	private List<Integer> flood(int first, boolean[] seen) {
		List<Integer> cells = new ArrayList<>();
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(first);
		seen[first] = true;
		while (!queue.isEmpty()) {
			int c = queue.poll();
			cells.add(c);
			for (int[] w : FlatPlan.WAYS) {
				int x = c / 16 + w[0], z = c % 16 + w[1];
				if (FlatPlan.in(x, z) && plan.kind[x * 16 + z] == FlatPlan.ROOM && !seen[x * 16 + z]) {
					seen[x * 16 + z] = true;
					queue.add(x * 16 + z);
				}
			}
		}
		return cells;
	}

	// ---- the floor cut into rooms ------------------------------------------------------------------------------

	/** One way of cutting a home: which room each cell is in (-1: wall), and the rooms with what is asked of them. */
	private static final class Cut {
		final int[] at = new int[256];
		int rooms;
		int[] cells, x1, z1, x2, z2, windows;
		/** Doorways that could be: {wall cell, room, room, 1 if the wall runs north-south}. */
		List<int[]> ways = new ArrayList<>();
		int idle; // cells of wall that part nothing

		int narrow(int r) {
			return Math.min(x2[r] - x1[r], z2[r] - z1[r]) + 1;
		}

		int longest(int r) {
			return Math.max(x2[r] - x1[r], z2[r] - z1[r]) + 1;
		}

		int rect(int r) {
			return (x2[r] - x1[r] + 1) * (z2[r] - z1[r] + 1);
		}
	}

	private Cut cut(List<Integer> cells, int want, Random dice) {
		Cut cut = new Cut();
		Arrays.fill(cut.at, -1);
		for (int c : cells)
			cut.at[c] = 0;
		List<List<Integer>> rooms = new ArrayList<>();
		rooms.add(cells);
		for (int tries = 0; rooms.size() < want && tries < 30; tries++) {
			int pick = 0;
			for (int r = 1; r < rooms.size(); r++)
				if (rooms.get(r).size() > rooms.get(pick).size())
					pick = r;
			if (dice.nextInt(4) == 0)
				pick = dice.nextInt(rooms.size());
			List<Integer> room = rooms.get(pick);
			if (room.size() < 16)
				continue;
			int[] seam = seam(cut.at, room, pick, dice);
			if (seam == null)
				continue;
			for (int c = seam[1]; c <= seam[2]; c++)
				cut.at[seam[0] == 1 ? seam[3] * 16 + c : c * 16 + seam[3]] = -1;
			List<List<Integer>> parts = parts(cut.at, room, pick);
			boolean good = parts.size() == 2 || parts.size() == 1 && rooms.size() == 1; // (a ring opened is still one room)
			for (List<Integer> part : parts) {
				int[] r = largest(part);
				int w = r[2] - r[0] + 1, d = r[3] - r[1] + 1, narrow = Math.min(w, d);
				good &= part.size() <= 14 ? narrow >= 2 && w * d >= part.size() * 0.8 && w * d >= 4 : narrow >= 3;
			}
			if (!good) {
				for (int c : room)
					cut.at[c] = pick;
				continue;
			}
			rooms.set(pick, parts.get(0));
			if (parts.size() == 2) {
				for (int c : parts.get(1))
					cut.at[c] = rooms.size();
				rooms.add(parts.get(1));
			}
		}
		measure(cut, rooms);
		return cut;
	}

	/** A run of cells right across a room, wall to wall: {1 if it runs north-south, from, to, its line}; or null. */
	private int[] seam(int[] at, List<Integer> room, int r, Random dice) {
		int c = room.get(dice.nextInt(room.size())), x = c / 16, z = c % 16;
		boolean alongZ = dice.nextBoolean();
		int from = alongZ ? z : x, to = from, line = alongZ ? x : z;
		while (from > 0 && is(at, r, alongZ, line, from - 1))
			from--;
		while (to < 15 && is(at, r, alongZ, line, to + 1))
			to++;
		if (to - from > 13)
			return null;
		boolean low = false, high = false;
		for (int k = from; k <= to; k++) {
			low |= line > 0 && is(at, r, alongZ, line - 1, k);
			high |= line < 15 && is(at, r, alongZ, line + 1, k);
		}
		return low && high ? new int[] { alongZ ? 1 : 0, from, to, line } : null;
	}

	/** {@link FlatPlan#largestRect}, by the heights of its columns: it is asked thousands of times a plan. */
	private static int[] largest(List<Integer> cells) {
		boolean[] has = new boolean[256];
		int x1 = 15, x2 = 0, z1 = 15, z2 = 0;
		for (int c : cells) {
			has[c] = true;
			x1 = Math.min(x1, c / 16);
			x2 = Math.max(x2, c / 16);
			z1 = Math.min(z1, c % 16);
			z2 = Math.max(z2, c % 16);
		}
		int[] tall = new int[16], best = null;
		int most = 0;
		for (int x = x1; x <= x2; x++) {
			for (int z = z1; z <= z2; z++)
				tall[z] = has[x * 16 + z] ? tall[z] + 1 : 0;
			for (int from = z1; from <= z2; from++)
				for (int to = from, low = 16; to <= z2 && tall[to] > 0; to++) {
					low = Math.min(low, tall[to]);
					int w = to - from + 1, size = low * w;
					// (of two as large the squarer)
					if (size > most || size == most && best != null
							&& Math.abs(low - w) < Math.abs(best[2] - best[0] - best[3] + best[1])) {
						most = size;
						best = new int[] { x - low + 1, from, x, to };
					}
				}
		}
		return best;
	}

	private static boolean is(int[] at, int r, boolean alongZ, int line, int k) {
		return at[alongZ ? line * 16 + k : k * 16 + line] == r;
	}

	private static List<List<Integer>> parts(int[] at, List<Integer> room, int r) {
		List<List<Integer>> parts = new ArrayList<>();
		boolean[] seen = new boolean[256];
		int[] stack = new int[256];
		for (int first : room) {
			if (seen[first] || at[first] != r)
				continue;
			List<Integer> part = new ArrayList<>();
			int n = 0;
			stack[n++] = first;
			seen[first] = true;
			while (n > 0) {
				int c = stack[--n];
				part.add(c);
				for (int[] w : FlatPlan.WAYS) {
					int x = c / 16 + w[0], z = c % 16 + w[1];
					if (FlatPlan.in(x, z) && at[x * 16 + z] == r && !seen[x * 16 + z]) {
						seen[x * 16 + z] = true;
						stack[n++] = x * 16 + z;
					}
				}
			}
			parts.add(part);
		}
		return parts;
	}

	private void measure(Cut cut, List<List<Integer>> rooms) {
		int n = cut.rooms = rooms.size();
		cut.cells = new int[n];
		cut.x1 = new int[n];
		cut.z1 = new int[n];
		cut.x2 = new int[n];
		cut.z2 = new int[n];
		cut.windows = new int[n];
		for (int r = 0; r < n; r++) {
			int[] rect = largest(rooms.get(r));
			cut.cells[r] = rooms.get(r).size();
			cut.x1[r] = rect[0];
			cut.z1[r] = rect[1];
			cut.x2[r] = rect[2];
			cut.z2[r] = rect[3];
			for (int c : rooms.get(r))
				cut.windows[r] += window[c] ? 1 : 0;
		}
		for (int x = 1; x < 15; x++)
			for (int z = 1; z < 15; z++) {
				int c = x * 16 + z;
				if (plan.kind[c] != FlatPlan.ROOM || cut.at[c] >= 0)
					continue; // (only a wall this cut made: no door goes through the stairwell's or to the neighbours)
				for (int alongZ = 0; alongZ < 2; alongZ++) {
					int a = cut.at[alongZ == 1 ? c - 16 : c - 1], b = cut.at[alongZ == 1 ? c + 16 : c + 1];
					if (a < 0 || b < 0 || cut.at[alongZ == 1 ? c - 1 : c - 16] >= 0 || cut.at[alongZ == 1 ? c + 1 : c + 16] >= 0)
						continue;
					if (a == b)
						cut.idle++;
					else
						cut.ways.add(new int[] { c, a, b, alongZ });
				}
			}
	}

	// ---- who is who ----------------------------------------------------------------------------------------------

	/** A cut with its parts given out: each room's part and the room its door is in (-1: the front door's). */
	private static final class Home {
		Cut cut;
		Role[] role;
		int[] parent;
		int root, great;
		double score;
	}

	private boolean home(List<Integer> cells, int unit) {
		// a front door is never on the flights themselves
		List<int[]> fronts = new ArrayList<>();
		for (int[] f : plan.frontDoors(cells)) {
			int hall = 2 * f[0] - f[1];
			if (!plan.flight[hall])
				fronts.add(f);
		}
		if (fronts.isEmpty())
			return false;
		Random dice = new Random(FlatPlan.mix(shape.seed() + unit * 0x9E3779B97F4A7C15L));
		int most = Math.max(4, Math.min(10, Math.round(cells.size() / 15f)));
		Home best = null;
		for (int t = 0; t < TRIES; t++) {
			Cut cut = cut(cells, Math.max(3, most - dice.nextInt(4)), dice);
			int tried = 0;
			for (int[] f : fronts) {
				int root = cut.at[f[1]];
				if (root < 0 || (tried >> root & 1) != 0)
					continue;
				tried |= 1 << root;
				Home home = parts(cut, root, cells.size());
				if (home != null && (best == null || home.score > best.score))
					best = home;
			}
		}
		if (best == null)
			return false;
		write(cells, unit, best, fronts, dice);
		return true;
	}

	/** The best parts this cut's rooms can have with the front door in {@code root}; null when a room cannot be got to. */
	private Home parts(Cut cut, int root, int all) {
		int n = cut.rooms;
		boolean[][] by = new boolean[n][n];
		int[][] wide = new int[n][n];
		for (int[] w : cut.ways) {
			by[w[1]][w[2]] = by[w[2]][w[1]] = true;
			wide[w[1]][w[2]]++;
			wide[w[2]][w[1]]++;
		}
		Home home = new Home();
		home.cut = cut;
		home.role = new Role[n];
		home.parent = new int[n];
		home.root = root;
		Arrays.fill(home.parent, -1);
		// the great room: the one the front door opens on, or the big one off the small hall it opens on
		int great = root;
		if (cut.cells[root] < GREAT) {
			great = -1;
			for (int r = 0; r < n; r++)
				if (r != root && by[root][r] && cut.cells[r] >= GREAT && (great < 0 || cut.cells[r] > cut.cells[great]))
					great = r;
			if (great < 0 || cut.cells[root] > 20)
				return null;
			home.role[root] = Role.FOYER;
			home.parent[great] = root;
		}
		if (cut.narrow(great) < 3)
			return null;
		home.role[great] = Role.LIVING;
		home.great = great;
		double score = 0;
		double share = all >= 110 ? 0.36 : 0.44;
		score -= Math.abs(cut.cells[great] - share * all) * 0.6;
		score += cut.narrow(great) >= 5 ? 20 : cut.narrow(great) >= 4 ? 12 : -18; // (a great room is no corridor)
		score += Math.min(30, cut.rect(great)) * 0.5;
		score += cut.windows[great] >= 3 ? 10 : -25;
		if (root != great)
			score += cut.cells[root] >= 6 && cut.cells[root] <= 14 ? 9 : cut.cells[root] > 14 ? -9 : 0;
		score -= cut.idle * 12;

		// its bedrooms: the biggest with a window that opens off the great room or the hall is the best one
		int master = -1;
		for (int r = 0; r < n; r++)
			if (home.role[r] == null && (by[great][r] || by[root][r]) && cut.windows[r] > 0 && cut.cells[r] >= 12 && cut.narrow(r) >= 3
					&& (master < 0 || cut.rect(r) > cut.rect(master)))
				master = r;
		if (master < 0)
			return null;
		home.role[master] = Role.BEDROOM;
		home.parent[master] = by[great][master] ? great : root;
		score += 25 - Math.abs(cut.cells[master] - 22) * 0.8 + (cut.narrow(master) >= 4 ? 8 : 0);

		// the kitchen, off the great room, with a wide way in
		int kitchen = -1;
		double kitchenBest = -99;
		for (int r = 0; r < n; r++)
			if (home.role[r] == null && by[great][r] && cut.cells[r] >= 9 && cut.cells[r] <= 26 && cut.narrow(r) >= 3) {
				double v = -Math.abs(cut.cells[r] - 15) + (wide[great][r] >= 2 ? 4 : 0) + (cut.windows[r] > 0 ? 2 : 0);
				if (v > kitchenBest) {
					kitchenBest = v;
					kitchen = r;
				}
			}
		if (kitchen >= 0) {
			home.role[kitchen] = Role.KITCHEN;
			home.parent[kitchen] = great;
			score += 25 + kitchenBest;
		} else
			score -= 15; // (it is part of the great room then: see zones)

		// the best bedroom's own bathroom, and one that can be got to without going through a bedroom
		int own = -1, shared = -1;
		for (int r = 0; r < n; r++)
			if (home.role[r] == null && cut.cells[r] <= 14 && cut.rect(r) >= 6) {
				boolean open = by[great][r] || by[root][r];
				if (by[master][r] && (own < 0 || (by[great][own] || by[root][own]) && !open
						|| (by[great][own] || by[root][own]) == open && cut.cells[r] > cut.cells[own] && cut.cells[r] <= 10))
					own = r;
			}
		for (int r = 0; r < n; r++)
			if (r != own && home.role[r] == null && cut.cells[r] <= 14 && cut.rect(r) >= 6 && (by[great][r] || by[root][r])
					&& (shared < 0 || Math.abs(cut.cells[r] - 8) < Math.abs(cut.cells[shared] - 8)))
				shared = r;
		if (own >= 0 && shared < 0 && (by[great][own] || by[root][own])) {
			shared = own; // one bathroom only: everybody's
			own = -1;
		}
		if (own >= 0) {
			home.role[own] = Role.BATHROOM;
			home.parent[own] = master;
			score += 18 - Math.abs(cut.cells[own] - 8) * 0.8 - (cut.windows[own] > 0 ? 1 : 0);
		}
		if (shared >= 0) {
			home.role[shared] = Role.BATHROOM;
			home.parent[shared] = by[root][shared] ? root : great;
			score += 20 - Math.abs(cut.cells[shared] - 7) * 0.8 - Math.min(3, cut.windows[shared]) * 0.6;
		} else
			return null;

		// the rest: a second and a third bedroom, a study, a wardrobe
		int bedrooms = 1;
		boolean study = false, wardrobe = false;
		List<Integer> rest = new ArrayList<>();
		for (int r = 0; r < n; r++)
			if (home.role[r] == null)
				rest.add(r);
		rest.sort((a, b) -> cut.rect(b) - cut.rect(a));
		for (int r : rest) {
			boolean open = by[great][r] || by[root][r];
			if (cut.cells[r] <= 9 && by[master][r] && !wardrobe) {
				home.role[r] = Role.WARDROBE;
				home.parent[r] = master;
				wardrobe = true;
				score += 8;
			} else if (open && cut.windows[r] > 0 && cut.cells[r] >= 12 && cut.narrow(r) >= 3 && bedrooms < 3
					&& !(bedrooms == 2 && !study && cut.cells[r] <= 16)) {
				home.role[r] = Role.BEDROOM;
				home.parent[r] = by[great][r] ? great : root;
				score += (bedrooms == 1 ? 18 : 2) - Math.abs(cut.cells[r] - 16) * 0.6;
				bedrooms++;
			} else if (open && cut.cells[r] >= 9 && cut.narrow(r) >= 3 && !study) {
				home.role[r] = Role.STUDY;
				home.parent[r] = by[great][r] ? great : root;
				study = true;
				score += 11 - Math.abs(cut.cells[r] - 12) * 0.5;
			} else if (open && cut.cells[r] >= 12 && cut.narrow(r) >= 3 && by[great][r]) {
				home.role[r] = Role.DINING;
				home.parent[r] = great;
				score += 4;
			} else if (cut.cells[r] <= 14 && (open || kitchen >= 0 && by[kitchen][r])) {
				home.role[r] = Role.STORE;
				home.parent[r] = kitchen >= 0 && by[kitchen][r] ? kitchen : by[great][r] ? great : root;
				score -= 6;
			} else
				return null; // nothing leads to it but somebody's bedroom
		}
		for (int r = 0; r < n; r++) {
			score -= (cut.cells[r] - cut.rect(r)) * (r == great ? 0.35 : 1.3);
			if (r != great && r != root && cut.longest(r) > cut.narrow(r) * 2.6)
				score -= 8;
		}
		home.score = score;
		return home;
	}

	// ---- into the plan ---------------------------------------------------------------------------------------------

	private void write(List<Integer> cells, int unit, Home home, List<int[]> fronts, Random dice) {
		Cut cut = home.cut;
		int base = plan.rooms.size();
		for (int c : cells)
			if (cut.at[c] < 0)
				plan.kind[c] = FlatPlan.WALL;
			else {
				plan.roomAt[c] = base + cut.at[c];
				plan.unitAt[c] = unit;
			}
		for (int r = 0; r < cut.rooms; r++) {
			Room room = new Room();
			room.unit = unit;
			room.role = home.role[r];
			room.x1 = cut.x1[r];
			room.z1 = cut.z1[r];
			room.x2 = cut.x2[r];
			room.z2 = cut.z2[r];
			room.cells = cut.cells[r];
			room.parent = home.parent[r] < 0 ? -1 : base + home.parent[r];
			plan.rooms.add(room);
		}
		for (int r = 0; r < cut.rooms; r++)
			if (home.parent[r] >= 0)
				plan.rooms.get(base + home.parent[r]).children++;

		// the front door: the one nearest the middle of the landing that opens on the right room
		int[] front = null;
		double nearest = 99;
		for (int[] f : fronts) {
			double far = Math.abs(f[0] / 16 - plan.lobbyAt / 16) + Math.abs(f[0] % 16 - plan.lobbyAt % 16) + 0.01 * dice.nextInt(20);
			if (cut.at[f[1]] == home.root && far < nearest) {
				nearest = far;
				front = f;
			}
		}
		plan.doors.add(new FlatPlan.Door(front[0] / 16, front[0] % 16, front[2] == 1, true, base + home.root, -1));

		// then outward from it, each room's door as near the way in as its wall allows: the less floor is walked over
		int[] entry = new int[cut.rooms];
		Arrays.fill(entry, -1);
		entry[home.root] = front[1];
		for (int turn = 0; turn < cut.rooms; turn++)
			for (int r = 0; r < cut.rooms; r++) {
				if (entry[r] >= 0 || home.parent[r] < 0 || entry[home.parent[r]] < 0)
					continue;
				int from = entry[home.parent[r]], bestAt = -1;
				double best = -1e9;
				for (int i = 0; i < cut.ways.size(); i++) {
					int[] w = cut.ways.get(i);
					if (!(w[1] == r && w[2] == home.parent[r] || w[2] == r && w[1] == home.parent[r]))
						continue;
					int in = side(w, r, cut), out = side(w, home.parent[r], cut);
					double v = -Math.abs(out / 16 - from / 16) - Math.abs(out % 16 - from % 16);
					if (home.role[r] == Role.BATHROOM)
						v += 6 * FlatPlan.standing(cut.x1[r], cut.z1[r], cut.x2[r], cut.z2[r], in);
					if (in / 16 < cut.x1[r] || in / 16 > cut.x2[r] || in % 16 < cut.z1[r] || in % 16 > cut.z2[r])
						v -= 8; // (into the room proper, not an alcove of it)
					if (v > best) {
						best = v;
						bestAt = i;
					}
				}
				int[] w = cut.ways.get(bestAt);
				entry[r] = side(w, r, cut);
				door(w, base + r, base + home.parent[r]);
				if (home.role[r] == Role.KITCHEN || home.role[r] == Role.DINING) {
					// a wide way in: up to three cells of the wall, side by side
					int more = 0;
					for (int d : new int[] { 1, -1, 2 })
						for (int[] v : cut.ways)
							if (more < 2 && v[3] == w[3] && v[0] == w[0] + d * (w[3] == 1 ? 1 : 16) && (v[1] == w[1] && v[2] == w[2])
									&& (d != 2 || more == 1 && open(w[0] + (w[3] == 1 ? 1 : 16)))) {
								door(v, base + r, base + home.parent[r]);
								more++;
							}
				}
			}
		zones(cells, home, base);
		plan.ways(cells, front[0], front[1], base, List.of());
		for (FlatPlan.Door d : plan.doors) // a wide way in is kept clear for all its width
			if (!d.front() && d.room() >= base) {
				int c = d.x() * 16 + d.z(), step = d.alongZ() ? 16 : 1;
				plan.way[c - step] = plan.way[c] = plan.way[c + step] = true;
			}
	}

	private boolean open(int c) {
		for (FlatPlan.Door d : plan.doors)
			if (d.x() * 16 + d.z() == c)
				return true;
		return false;
	}

	private void door(int[] w, int room, int from) {
		plan.doors.add(new FlatPlan.Door(w[0] / 16, w[0] % 16, w[3] == 1, false, room, from));
	}

	/** The cell of room {@code r} beside a doorway. */
	private static int side(int[] w, int r, Cut cut) {
		int low = w[3] == 1 ? w[0] - 16 : w[0] - 1, high = w[3] == 1 ? w[0] + 16 : w[0] + 1;
		return cut.at[low] == r ? low : high;
	}

	/**
	 * The great room's floor in rectangles, each with its own part and nothing between them: where one sits, by the
	 * windows, where one eats, by the kitchen, and what is over a second place to sit.
	 */
	private void zones(List<Integer> cells, Home home, int base) {
		Room great = plan.rooms.get(base + home.great);
		List<Integer> rest = new ArrayList<>();
		for (int c : cells)
			if (home.cut.at[c] == home.great)
				rest.add(c);
		List<Room> zones = new ArrayList<>();
		while (!rest.isEmpty() && zones.size() < 5) {
			int[] r = largest(rest);
			if (r[2] - r[0] < 2 || r[3] - r[1] < 2)
				break;
			FlatPlan.halve(r, zones);
			rest.removeIf(c -> c / 16 >= r[0] && c / 16 <= r[2] && c % 16 >= r[1] && c % 16 <= r[3]);
		}
		if (zones.size() < 2)
			return;
		zones.sort((a, b) -> b.cells - a.cells);
		Room sit = null, eat = null;
		for (Room zone : zones) {
			zone.unit = great.unit;
			if (sit == null || windows(zone) + zone.cells * 0.25 > windows(sit) + sit.cells * 0.25)
				sit = zone;
		}
		sit.role = Role.LIVING;
		int[] pass = null;
		for (FlatPlan.Door d : plan.doors)
			if (!d.front() && plan.rooms.get(d.room()).role == Role.KITCHEN && plan.rooms.get(d.room()).unit == great.unit)
				pass = new int[] { d.x(), d.z() };
		double near = 1e9;
		for (Room zone : zones)
			if (zone != sit) {
				double far = pass == null ? -zone.cells
						: Math.max(0, Math.max(zone.x1 - pass[0], pass[0] - zone.x2)) + Math.max(0, Math.max(zone.z1 - pass[1], pass[1] - zone.z2));
				if (far < near) {
					near = far;
					eat = zone;
				}
			}
		// no kitchen of its own: one end of the great room is it, where the least daylight falls
		Room cook = null;
		if (pass == null)
			for (Room zone : zones)
				if (zone != sit && zone.cells >= 9 && (cook == null || windows(zone) < windows(cook)))
					cook = zone;
		for (Room zone : zones)
			if (zone != sit)
				zone.role = zone == cook ? Role.KITCHEN : zone == eat || cook == eat ? Role.DINING : Role.LOUNGE;
		great.zones = zones;
	}

	private int windows(Room zone) {
		int n = 0;
		for (int x = zone.x1; x <= zone.x2; x++)
			for (int z = zone.z1; z <= zone.z2; z++)
				n += window[x * 16 + z] ? 1 : 0;
		return n;
	}
}
