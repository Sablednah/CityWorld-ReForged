package me.daddychurchill.CityWorld.Support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * One chunk of a shop, planned before anything is drawn (8.2): the checkout by the way in, its keeper behind it, and
 * behind that the goods in rows with aisles running back from the door, shelves along the walls, a stock room at the
 * back of a larger one.
 *
 * <p>The owner, 2026-12-28: "shops kinda have it but its a bit disorganised. Would be good to have a cleaer checkout
 * with the cash register(s) ot it - and rows of shelves with goods ... in summary - so walking in makes you think
 * "shop" right away."
 *
 * <p>Every chunk of a store is a shop of its own (its trade, its keeper, its sign), so each is walled off from the
 * next ({@link Shape#partyWalls}) but for an opening two cells wide: a chunk in the middle of a block has no street
 * door, and is walked into through its neighbour. Each chunk builds the wall on its own north and west edge, as
 * {@link FlatPlan} does.
 *
 * <p>Order: the floor before each way in is kept; the counter is stood where it is met first ({@link #checkout});
 * the stock room; then the largest rectangle of floor left is laid with shelves, and the next ({@link #fill}). A
 * piece that would cut off floor or another piece is not stood ({@link FloorGrid#sound}).
 */
public final class ShopPlan extends FloorGrid {

	/** What a floor of the shop is: the shop itself, a further sales floor upstairs, or its store. */
	public enum Use {
		SHOP, SALES, STORE
	}

	/**
	 * {@code tills}: how many on the counter. {@code aisle}: how wide the walk between two rows is where there is
	 * room. {@code stockRoom}: whether it has one. {@code stock}: how many places on the shelves are containers of
	 * the shop's goods. {@code fitting}: a place to try clothes on.
	 */
	public record Brief(Use use, int tills, int aisle, boolean stockRoom, int stock, boolean fitting) {
	}

	/**
	 * As {@link OfficePlan.Shape}. {@code entrances}: the cell inside the street door on the north, south, west and
	 * east side, -1 where there is none. {@code partyWalls}: a wall toward the next shop, with an opening in it
	 * (each chunk builds the one on its north and on its west).
	 */
	public record Shape(int x1, int x2, int z1, int z2, boolean[] open, boolean[] solid, boolean[] block,
			boolean[] hall, int[] entrances, boolean partyWalls, long seed, Brief brief) {
	}

	private final Shape shape;
	private final Brief brief;
	/** The way in the counter stands by: a cell, and the side of the shop it is on; -1 upstairs. */
	public int entrance = -1, front = -1;
	/** The keeper's place behind the trade's own block, {@code x * 16 + z}; -1 for none. */
	public int keeper = -1;
	public final List<Integer> lights = new ArrayList<>();
	private int tillSteps, roomStock, otherWay = -1, otherSide = -1;

	private ShopPlan(Shape s) {
		super(s.x1, s.x2, s.z1, s.z2, s.open, s.solid, s.block, s.hall, s.seed);
		shape = s;
		brief = s.brief;
	}

	/** The cells that can be walked to from one, over cells that are clear. */
	public static boolean[] reached(boolean[] clear, int from) {
		boolean[] floor = new boolean[256];
		int[] stack = new int[256];
		int n = 0;
		if (from >= 0 && from < 256 && clear[from]) {
			floor[from] = true;
			stack[n++] = from;
		}
		while (n > 0) {
			int c = stack[--n];
			for (int d = 0; d < 4; d++) {
				int x = c / 16 + DX[d], z = c % 16 + DZ[d];
				if (in(x, z) && clear[at(x, z)] && !floor[at(x, z)]) {
					floor[at(x, z)] = true;
					stack[n++] = at(x, z);
				}
			}
		}
		return floor;
	}

	/**
	 * The shape of a shop that is a house's ground floor, whatever outline its rooms leave it: {@code floor} the cells
	 * of it, {@code wall} those a shelf can stand against, {@code door} the cell inside its street door, on that
	 * {@code side}, {@code kept} cells to be walked to besides (the foot of the stairs).
	 */
	public static Shape house(boolean[] floor, boolean[] wall, int door, int side, int[] kept, long seed, Brief brief) {
		int x1 = 15, x2 = 0, z1 = 15, z2 = 0;
		boolean[] solid = new boolean[256], block = new boolean[256], hall = new boolean[256];
		for (int c = 0; c < 256; c++) {
			solid[c] = !floor[c];
			block[c] = !floor[c] && wall[c];
			if (floor[c]) {
				x1 = Math.min(x1, c / 16);
				x2 = Math.max(x2, c / 16);
				z1 = Math.min(z1, c % 16);
				z2 = Math.max(z2, c % 16);
			}
		}
		for (int c : kept)
			if (c >= 0 && c < 256 && floor[c])
				hall[c] = true;
		int[] entrances = { -1, -1, -1, -1 };
		entrances[side] = door;
		return new Shape(x1, x2, z1, z2, new boolean[4], solid, block, hall, entrances, false, seed, brief);
	}

	/** The plan, or null where there is no floor to plan. */
	public static ShopPlan of(Shape shape) {
		return of(shape, false);
	}

	/** {@code lined}: whatever wall the rows leave bare has shelves too (a house's rooms are no one rectangle). */
	public static ShopPlan of(Shape shape, boolean lined) {
		if (shape.x2 - shape.x1 < 4 || shape.z2 - shape.z1 < 4)
			return null;
		ShopPlan plan = new ShopPlan(shape);
		plan.lined = lined;
		return plan.build() ? plan : null;
	}

	private boolean lined;

	private boolean build() {
		if (shape.partyWalls)
			partyWalls();
		wayIn();
		closePockets();
		int floor = 0;
		for (int c = 0; c < 256; c++)
			floor += kind[c] == OPEN || kind[c] == HALL ? 1 : 0;
		if (floor < 16)
			return false;
		// (a floor the stairs cut in two may have no room for a counter by its street door: by the next shop's then)
		if (brief.use == Use.SHOP && !checkout() && otherWay >= 0 && otherWay != entrance) {
			entrance = otherWay;
			front = otherSide;
			checkout();
		}
		if (brief.stockRoom)
			addRoom(new Wanted("stock", 2, 3, 4, 7, -0.2, 0.15));
		if (brief.fitting)
			fittingCorner();
		boolean[] done = new boolean[256];
		if (front >= 0) { // the floor along the shop window stays clear, and no goods are met before the till
			int[] far = steps(entrance);
			for (int c = 0; c < 256; c++)
				done[c] = in(c) < 2 || far[c] >= 0 && far[c] < tillSteps;
		}
		boolean[] clear = done.clone();
		for (int i = 0; i < 12; i++) {
			int[] r = largestFree(done);
			if (r == null || Math.max(r[2] - r[0], r[3] - r[1]) < 1)
				break;
			fill(r);
			for (int x = r[0]; x <= r[2]; x++)
				for (int z = r[1]; z <= r[3]; z++)
					done[at(x, z)] = true;
		}
		if (lined)
			lineWalls(clear);
		stock();
		for (int x = 3; x < 16; x += 4)
			for (int z = 3; z < 16; z += 4)
				if (kind[at(x, z)] == OPEN || kind[at(x, z)] == HALL)
					lights.add(at(x, z));
		return true;
	}

	/** How far into the shop a cell is from its front wall. */
	private int in(int c) {
		int x = c / 16, z = c % 16, ex = entrance / 16, ez = entrance % 16;
		return switch (front) {
		case 0 -> z - ez;
		case 1 -> ez - z;
		case 2 -> x - ex;
		case 3 -> ex - x;
		default -> 16;
		};
	}

	/** Keeps the floor before each way in, and finds the one the shop's counter stands by. */
	private void wayIn() {
		int[] order = { 2, 0, 3, 1 }; // the west or the north door carries the sign, where there are two
		boolean any = false;
		for (int c = 0; c < 256; c++)
			any |= kind[c] == HALL;
		for (int side : order) {
			int e = shape.entrances.length == 4 ? shape.entrances[side] : -1;
			if (e < 0 || kind[e] != OPEN && kind[e] != HALL)
				continue;
			boolean main = front < 0;
			if (main) {
				front = side;
				entrance = e;
			}
			int half = main ? 1 : 0, deep = main ? 2 : 1;
			for (int k = -half; k <= half; k++)
				for (int d = 0; d < deep; d++)
					keep(e / 16 + (side < 2 ? k : -d * DX[side]), e % 16 + (side < 2 ? -d * DZ[side] : k));
		}
		int through = -1, from = -1;
		for (int side : order)
			if (open[side])
				for (int k = 7; k <= 8; k++) {
					int x = side == 2 ? 0 : side == 3 ? 15 : k, z = side == 0 ? 0 : side == 1 ? 15 : k;
					keep(x, z);
					keep(x - DX[side], z - DZ[side]);
					if (through < 0 && kind[at(x, z)] == HALL) {
						through = at(x, z);
						from = side;
					}
				}
		otherWay = through;
		otherSide = from;
		if (front < 0 && through >= 0 && brief.use == Use.SHOP) {
			front = from;
			entrance = through;
		}
		if (front < 0 && !any)
			for (int c = 0; c < 256; c++)
				if (kind[c] == OPEN && walled(c / 16, c % 16 - 1)) {
					kind[c] = HALL;
					break;
				}
		if (brief.use != Use.SHOP)
			front = entrance = -1;
	}

	private void keep(int x, int z) {
		if (free(x, z))
			kind[at(x, z)] = HALL;
	}

	/**
	 * The counter: a straight run with the tills on it, the keeper behind with a wall at their back where there is
	 * one, met three or so cells in from the door, its front to whoever comes in. The best place that leaves every
	 * way open; the floor each side of it is kept.
	 */
	private boolean checkout() {
		record Spot(int x, int z, int side, boolean ns, double worth) {
		}
		for (int tills = brief.tills; tills >= 1; tills--)
			for (int length = 2 * tills + 1; length >= (tills == 1 ? 2 : 2 * tills + 1); length--) {
				List<Spot> spots = new ArrayList<>();
				int ex = entrance / 16, ez = entrance % 16;
				int[] far = steps(entrance);
				for (int side = 0; side < 4; side++) // the customer's side
					for (int x = x1; x <= x2; x++)
						for (int z = z1; z <= z2; z++) {
							boolean ns = side < 2;
							double worth = 0;
							int near = 99, backed = 0;
							boolean fits = true;
							for (int k = 0; k < length && fits; k++) {
								int cx = x + (ns ? k : 0), cz = z + (ns ? 0 : k);
								int fx = cx + DX[side], fz = cz + DZ[side], bx = cx - DX[side], bz = cz - DZ[side];
								fits = free(cx, cz) && floor(fx, fz) && inside(fx, fz) && free(bx, bz);
								near = Math.min(near, inside(fx, fz) && in(fx, fz) && far[at(fx, fz)] >= 0 ? far[at(fx, fz)] : 99);
								backed += walled(bx - DX[side], bz - DZ[side]) ? 1 : 0;
							}
							if (!fits || near == 99)
								continue;
							int mx = x + (ns ? length / 2 : 0), mz = z + (ns ? 0 : length / 2);
							int toward = (ex - mx) * DX[side] + (ez - mz) * DZ[side];
							worth += -2.0 * Math.abs(near - 3) + 6.0 * backed / length + (toward > 0 ? 4 : 0)
									- 0.4 * in(at(mx, mz)) + tie(x, z, side);
							spots.add(new Spot(x, z, side, ns, worth));
						}
				spots.sort((a, b) -> Double.compare(b.worth, a.worth));
				for (int i = 0; i < spots.size() && i < 40; i++) {
					Spot s = spots.get(i);
					if (stand(s.x, s.z, s.side, s.ns, length, tills, far))
						return true;
				}
			}
		return false;
	}

	private boolean stand(int x, int z, int side, boolean ns, int length, int tills, int[] far) {
		int size = items.size(), run = runs++, ex = entrance / 16, ez = entrance % 16;
		byte[] was = kind.clone();
		int lastX = x + (ns ? length - 1 : 0), lastZ = z + (ns ? 0 : length - 1);
		// the trade's own block at the end away from the door, the tills from the other end on
		boolean jobLast = Math.abs(lastX - ex) + Math.abs(lastZ - ez) >= Math.abs(x - ex) + Math.abs(z - ez);
		for (int k = 0; k < length; k++) {
			int cx = x + (ns ? k : 0), cz = z + (ns ? 0 : k), n = jobLast ? length - 1 - k : k;
			What what = n == 0 ? What.JOB : (n % 2 == 1 && (n + 1) / 2 <= tills) ? What.TILL : What.SHOP_COUNTER;
			put(what, cx, cz, side, run);
			keep(cx + DX[side], cz + DZ[side]);
			keep(cx - DX[side], cz - DZ[side]);
			if (n == 0)
				keeper = at(cx - DX[side], cz - DZ[side]);
		}
		// a customer comes to it as directly as before it stood there, not round behind it
		int[] now = steps(entrance);
		boolean met = false;
		tillSteps = 99;
		for (int i = size; i < items.size(); i++) {
			Item t = items.get(i);
			int c = at(t.x() + DX[side], t.z() + DZ[side]);
			if (t.what() == What.TILL && now[c] >= 0) {
				met |= now[c] <= far[c] + 1;
				tillSteps = Math.min(tillSteps, now[c]);
			}
		}
		if (met && sound())
			return true;
		undo(size);
		keeper = -1;
		tillSteps = 0;
		System.arraycopy(was, 0, kind, 0, 256);
		return false;
	}

	// ---- the stock room, and a place to try things on -------------------------------------------------------

	/** The stock room goes to the back: as far from the way in as there is. */
	@Override
	double favour(Wanted want, int rx1, int rz1, int rx2, int rz2) {
		if (entrance < 0)
			return 0;
		return 0.8 * in(at((rx1 + rx2) / 2, (rz1 + rz2) / 2)) + 3;
	}

	/** Stock against the walls, a way in kept to the far end. */
	@Override
	boolean furnish(Room room) {
		View v = new View(room);
		int run = runs++, stocked = 0;
		for (int u = 0; u < v.width; u++)
			for (int d = 0; d < v.depth; d++) {
				boolean side = v.width >= v.depth ? d == 0 : u == v.width - 1 || u == 0 && v.doorU() != 0;
				if (!side || u == v.doorU() && d == v.depth - 1)
					continue;
				int size = items.size();
				// every other one the shop's own stock, until it has what it is given
				boolean stock = roomStock < brief.stock && stocked % 2 == 0;
				// along the far wall it faces the door, along a side wall the middle of the room
				int front = v.width >= v.depth ? v.toDoor : u == 0 ? v.away : opposite(v.away);
				put(stock ? What.STOCK : What.STORAGE, v.x(u, d), v.z(u, d), front, run);
				if (!sound())
					undo(size);
				else {
					stocked++;
					roomStock += stock ? 1 : 0;
				}
			}
		return true;
	}

	/** Two places to try clothes on: screens standing out from a wall, away from the door. */
	private void fittingCorner() {
		int[] best = null;
		double most = 0;
		for (int side = 0; side < 4; side++)
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++) {
					boolean ns = side < 2, fits = true;
					for (int k = 0; k < 5 && fits; k++) {
						int cx = x + (ns ? k : 0), cz = z + (ns ? 0 : k);
						fits = free(cx, cz) && walled(cx + DX[side], cz + DZ[side]) && free(cx - DX[side], cz - DZ[side]);
					}
					double worth = entrance < 0 ? 0 : in(at(x, z)) + tie(x, z, side);
					if (fits && (best == null || worth > most)) {
						best = new int[] { x, z, side };
						most = worth;
					}
				}
		if (best == null)
			return;
		int size = items.size(), run = runs++;
		boolean ns = best[2] < 2;
		byte[] was = kind.clone();
		for (int k = 0; k < 5; k++) {
			int cx = best[0] + (ns ? k : 0), cz = best[1] + (ns ? 0 : k);
			if (k % 2 == 0)
				put(What.SCREEN, cx, cz, opposite(best[2]), run);
			else {
				put(What.MAT, cx, cz, opposite(best[2]), run);
				kind[at(cx, cz)] = HALL;
			}
			keep(cx - DX[best[2]], cz - DZ[best[2]]);
		}
		if (!sound()) {
			undo(size);
			System.arraycopy(was, 0, kind, 0, 256);
		}
	}

	// ---- the rows -------------------------------------------------------------------------------------------

	private record Layout(boolean rowsAlongX, String lanes, int cross, double worth) {
	}

	/**
	 * Lays shelves in a rectangle of floor: {@code w} against a wall, {@code r} a row standing free with a walk on
	 * both sides, {@code a} the walk. Rows that run back from the door count for more than rows across the shop.
	 */
	private void fill(int[] r) {
		List<Layout> ways = new ArrayList<>();
		for (int turn = 0; turn < 2; turn++) {
			boolean alongX = turn == 0;
			int across = alongX ? r[3] - r[1] + 1 : r[2] - r[0] + 1, along = alongX ? r[2] - r[0] + 1 : r[3] - r[1] + 1;
			boolean back = front >= 0 && (front < 2) != alongX;
			int low = alongX ? 0 : 2;
			boolean wallLow = side(r, low, true), wallHigh = side(r, low + 1, true);
			boolean walkLow = side(r, low, false), walkHigh = side(r, low + 1, false);
			for (int aisle = brief.aisle; aisle >= 1; aisle--) {
				List<String> found = new ArrayList<>();
				lanes("", across, aisle, wallLow, wallHigh, walkLow, walkHigh, found);
				for (String lanes : found)
					for (int cross = 0; cross < 4; cross++) { // a walk across the low end, the high end, both, neither
						int length = along - Integer.bitCount(cross);
						if (length < 2 && along > 2 || length < 1)
							continue;
						int rows = 0, free = 0;
						for (int i = 0; i < lanes.length(); i++) {
							rows += lanes.charAt(i) != 'a' ? 1 : 0;
							free += lanes.charAt(i) == 'r' ? 1 : 0;
						}
						if (rows > 0)
							ways.add(new Layout(alongX, lanes, cross, (rows + 0.25 * free) * length * (back ? 1.35 : 1)
									* (aisle == brief.aisle ? 1 : 0.6) + 0.4 * tie(turn, cross, lanes.hashCode())));
					}
			}
		}
		ways.sort((a, b) -> Double.compare(b.worth, a.worth));
		int size = items.size();
		for (int i = 0; i < ways.size() && i < 80; i++) {
			if (lay(r, ways.get(i)) && sound())
				return;
			undo(size);
		}
	}

	/**
	 * Shelves along the walls that are still bare, the longest first: never a cell of {@code clear}, never in an
	 * opening of a wall, and two cells of walk before each.
	 */
	private void lineWalls(boolean[] clear) {
		List<int[]> walls = new ArrayList<>(); // side, first cell, step, length
		for (int side = 0; side < 4; side++) {
			int px = side < 2 ? 1 : 0, pz = 1 - px;
			for (int line = 0; line < 16; line++)
				for (int k = 0, from = -1; k <= 16; k++) {
					int x = px * k + pz * line, z = pz * k + px * line;
					boolean fits = k < 16 && !clear[at(x, z)] && free(x, z) && walled(x + DX[side], z + DZ[side])
							&& !(side == front && outer(x + DX[side], z + DZ[side]))
							&& (walled(x + DX[side] + px, z + DZ[side] + pz) || walled(x + DX[side] - px, z + DZ[side] - pz));
					if (fits && from < 0)
						from = k;
					else if (!fits && from >= 0) {
						walls.add(new int[] { side, at(px * from + pz * line, pz * from + px * line), at(px, pz), k - from });
						from = -1;
					}
				}
		}
		walls.sort((a, b) -> b[3] - a[3]);
		for (int[] w : walls) {
			int run = runs++, away = opposite(w[0]);
			for (int k = 0; k < w[3]; k++) {
				int c = w[1] + k * w[2], x = c / 16, z = c % 16, size = items.size();
				if (!free(x, z) || !floor(x + DX[away], z + DZ[away]) || !floor(x + 2 * DX[away], z + 2 * DZ[away])
						|| faced(x, z))
					continue;
				put(What.WALL_SHELF, x, z, away, run);
				if (!sound())
					undo(size);
			}
		}
	}

	/** Whether something more may stand here once the shop is laid out (a cash machine): off the walks, before no shelf. */
	public boolean spare(int x, int z) {
		if (!in(x, z) || !free(x, z) || faced(x, z))
			return false;
		int size = items.size();
		put(What.STOCK, x, z, 0, -1);
		boolean stays = sound();
		undo(size);
		return stays;
	}

	/** Whether a piece beside this cell has its front to it. */
	private boolean faced(int x, int z) {
		for (int d = 0; d < 4; d++) {
			int nx = x + DX[d], nz = z + DZ[d];
			if (in(nx, nz) && piece[at(nx, nz)] != null && piece[at(nx, nz)].side() == opposite(d))
				return true;
		}
		return false;
	}

	/** Whether every cell along one side of a rectangle is wall (not the shop's front), or every one walked floor. */
	private boolean side(int[] r, int side, boolean wall) {
		boolean ns = side < 2;
		for (int k = ns ? r[0] : r[1]; k <= (ns ? r[2] : r[3]); k++) {
			int x = ns ? k : side == 2 ? r[0] - 1 : r[2] + 1, z = ns ? side == 0 ? r[1] - 1 : r[3] + 1 : k;
			if (wall ? !walled(x, z) || side == front && outer(x, z) : !(in(x, z) && kind[at(x, z)] == HALL))
				return false;
		}
		return true;
	}

	private void lanes(String so, int left, int aisle, boolean wallLow, boolean wallHigh, boolean walkLow,
			boolean walkHigh, List<String> found) {
		if (found.size() > 300)
			return;
		boolean start = so.isEmpty();
		if (left == 0) {
			char last = so.charAt(so.length() - 1);
			if (last != 'r' || walkHigh)
				found.add(so);
			return;
		}
		int walked = 0;
		for (int i = so.length() - 1; i >= 0 && so.charAt(i) == 'a'; i--)
			walked++;
		boolean ready = walked >= aisle || walked == so.length() && (walkLow || walked > 0);
		lanes(so + "a", left - 1, aisle, wallLow, wallHigh, walkLow, walkHigh, found);
		if (start && wallLow)
			lanes("w", left - 1, aisle, wallLow, wallHigh, walkLow, walkHigh, found);
		if (left == 1 && wallHigh && ready)
			found.add(so + "w");
		else if (ready && (left > aisle || left == 1 && walkHigh || !wallHigh && left > 1))
			lanes(so + "r", left - 1, aisle, wallLow, wallHigh, walkLow, walkHigh, found);
	}

	private boolean lay(int[] r, Layout way) {
		boolean x = way.rowsAlongX;
		int along = x ? r[2] - r[0] + 1 : r[3] - r[1] + 1;
		int from = way.cross & 1, to = along - 1 - (way.cross >> 1);
		int gap = to - from + 1 > 9 ? (from + to) / 2 : -1; // a long row is broken by a walk through it
		int low = x ? 0 : 2;
		for (int t = 0; t < way.lanes.length(); t++) {
			char lane = way.lanes.charAt(t);
			if (lane == 'a')
				continue;
			int run = runs++;
			for (int k = from; k <= to; k++) {
				if (k == gap) {
					run = runs++;
					if (lane == 'r')
						continue;
				}
				int cx = x ? r[0] + k : r[0] + t, cz = x ? r[1] + t : r[1] + k;
				if (!free(cx, cz))
					return false;
				// a shelf on the wall never beside a way in: the door would open on it
				put(lane == 'w' ? What.WALL_SHELF : What.ROW, cx, cz, lane == 'w' && t > 0 ? low : low + 1, run);
			}
		}
		return true;
	}

	/** Turns some of the shelves into containers of the shop's goods, at the ends of rows first; upstairs in a store,
	 *  the rest into storage. */
	private void stock() {
		List<double[]> ends = new ArrayList<>();
		for (int i = 0; i < items.size(); i++) {
			Item it = items.get(i);
			if (it.what() != What.ROW && it.what() != What.WALL_SHELF)
				continue;
			int same = 0;
			for (int d = 0; d < 4; d++) {
				int nx = it.x() + DX[d], nz = it.z() + DZ[d];
				same += in(nx, nz) && piece[at(nx, nz)] != null && piece[at(nx, nz)].run() == it.run() ? 1 : 0;
			}
			ends.add(new double[] { same + tie(it.x(), it.z(), 77) * 2, i });
		}
		ends.sort((a, b) -> Double.compare(a[0], b[0]));
		for (int n = 0; n < ends.size(); n++) {
			int i = (int) ends.get(n)[1];
			Item it = items.get(i);
			What what = n < brief.stock - roomStock ? What.STOCK : brief.use == Use.STORE ? What.STORAGE : it.what();
			if (what == it.what())
				continue;
			Item now = new Item(what, it.x(), it.z(), it.side(), it.run());
			items.set(i, now);
			piece[at(it.x(), it.z())] = now;
		}
	}

	// ---- for the harness (never called in the game) ----------------------------------------------------------

	/** The walk from the way in to each cell; -1 where there is none. */
	public int[] steps(int from) {
		int[] far = new int[256];
		java.util.Arrays.fill(far, -1);
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		far[from] = 0;
		queue.add(from);
		while (!queue.isEmpty()) {
			int c = queue.poll();
			for (int d = 0; d < 4; d++) {
				int nx = c / 16 + DX[d], nz = c % 16 + DZ[d];
				if (floor(nx, nz) && far[at(nx, nz)] < 0) {
					far[at(nx, nz)] = far[c] + 1;
					queue.add(at(nx, nz));
				}
			}
		}
		return far;
	}

	@Override
	public List<String> faults() {
		List<String> out = super.faults();
		if (brief.use != Use.SHOP)
			return out;
		int[] far = steps(entrance);
		int till = 999;
		List<Integer> shelves = new ArrayList<>();
		for (Item i : items) {
			int near = 999;
			for (int d = 0; d < 4; d++) {
				int nx = i.x() + DX[d], nz = i.z() + DZ[d];
				if (in(nx, nz) && far[at(nx, nz)] >= 0 && (i.what() != What.TILL || d == i.side()))
					near = Math.min(near, far[at(nx, nz)]);
			}
			if (i.what() == What.TILL)
				till = Math.min(till, near);
			if (i.what() == What.ROW || i.what() == What.WALL_SHELF)
				shelves.add(near);
		}
		if (till == 999)
			out.add("no checkout");
		else if (!shelves.isEmpty()) {
			java.util.Collections.sort(shelves);
			if (till > shelves.get(shelves.size() / 2))
				out.add("checkout behind the goods: " + till + " steps, half the shelves within " + shelves.get(shelves.size() / 2));
		}
		return out;
	}
}
