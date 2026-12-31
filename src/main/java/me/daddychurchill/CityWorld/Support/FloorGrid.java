package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

/**
 * One chunk of one storey as a grid of cells, with what stands in each: what {@link OfficePlan} and {@link ShopPlan}
 * plan on (8.2). Every piece of furniture is on the plan ({@link #items}), so the plan can be WALKED before a block is
 * placed: {@link #faults()} is that walk, and a planner that would block a way puts the piece somewhere else or leaves
 * it out ({@link #sound()} after every group of pieces).
 *
 * <p>Cells are {@code x * 16 + z}. Sides are numbered 0 north, 1 south, 2 west, 3 east, as {@link FlatPlan} has them.
 * No Minecraft class is used here or in the two planners: a plan is a pure function of its shape, and can be tried by
 * the thousand outside the game.
 */
public abstract class FloorGrid {

	/**
	 * What a cell is. {@link #OUT}: not this floor's (outside the walls, a flight and the walls round it, an atrium).
	 * {@link #WALL}: a wall this plan builds. {@link #HALL}: floor kept clear for walking. {@link #ROOM}: floor of a
	 * walled room. {@link #OPEN}: the open floor.
	 */
	public static final byte OUT = 0, WALL = 1, HALL = 2, ROOM = 3, OPEN = 4;

	/** What stands in a cell (every one of them blocks the way, but a carpet). */
	public enum What {
		/** An office. The desk's {@code side} is the side it is sat at; a seat's is the way its sitter looks. */
		DESK, SEAT, PARTITION, TABLE, CABINET, COOLER, COPIER, PLANT, SOFA, LOW_TABLE, FRIDGE, COUNTER, SINK, BOOKS,
		/** Hung flat on a wall at head height, walked past; {@code side}: into the room. */
		WHITEBOARD,
		/** A shop. A counter's, a till's and a shelf's {@code side} is the customer's. {@link #JOB}: the trade's own
		 *  block, at the end of the counter. {@link #ROW}: a shelf that stands free, met from both sides;
		 *  {@link #WALL_SHELF}: one with its back to a wall. {@link #STOCK}: a container of the shop's goods. */
		SHOP_COUNTER, TILL, JOB, ROW, WALL_SHELF, STOCK, STORAGE, SCREEN,
		/** A carpet: walked over. */
		MAT,
		/** An office's filing cabinets, a run of them against a wall; {@code side}: into the room. */
		FILING,
		/** A washroom. {@code side}: the way its user comes to it. A {@link #STALL_PANEL}'s and a {@link #STALL_DOOR}'s is
		 *  the way out of the cubicle: the door is walked through, and the cell it stands in is stood in. A
		 *  {@link #DRYER} hangs on a wall as a whiteboard does. */
		TOILET, BASIN, STALL_PANEL, STALL_DOOR, DRYER,
		/** A civic building ({@link CivicPlan}). A blackboard hangs on a wall as a whiteboard does; a bar is a court's
		 *  joinery, a block high, with somebody behind it; a pew's {@code side} is the way its sitter looks. */
		BOARD, LECTERN, PEW, BAR,
		/** A fire station's and a cell's. A bed is two cells of one run: its head, whose {@code side} is the way to its
		 *  foot, and {@link #BED_FOOT}. A locker's {@code side} is the way it opens. */
		BED, BED_FOOT, LOCKER,
		/** A warehouse's. A rack stands from the floor to over a man's head and is got to from one side at least; a
		 *  pallet has goods on it, or none. */
		RACK, PALLET
	}

	/** One piece. {@code run}: pieces of one run (a bench of desks, a row of shelves) share a number. */
	public record Item(What what, int x, int z, int side, int run) {
	}

	/** A walled room. The rectangle is its floor, inclusive; {@code doorX, doorZ} is a cell of its wall. */
	public static final class Room {
		public final String use;
		public final int x1, z1, x2, z2;
		public int doorX, doorZ;
		/** Which wall the door is in. */
		public int doorSide;

		Room(String use, int x1, int z1, int x2, int z2) {
			this.use = use;
			this.x1 = x1;
			this.z1 = z1;
			this.x2 = x2;
			this.z2 = z2;
		}

		public int cells() {
			return (x2 - x1 + 1) * (z2 - z1 + 1);
		}

		boolean has(int x, int z) {
			return x >= x1 && x <= x2 && z >= z1 && z <= z2;
		}
	}

	static final int[] DX = { 0, 0, -1, 1 }, DZ = { -1, 1, 0, 0 };

	static int opposite(int side) {
		return side ^ 1;
	}

	static int at(int x, int z) {
		return x * 16 + z;
	}

	static boolean in(int x, int z) {
		return x >= 0 && x < 16 && z >= 0 && z < 16;
	}

	public final byte[] kind = new byte[256];
	public final Item[] piece = new Item[256];
	public final List<Item> items = new ArrayList<>();
	public final List<Room> rooms = new ArrayList<>();
	/** The room each ROOM cell belongs to. */
	public final int[] roomAt = new int[256];
	/** Cells this plan's own doors stand in (kind WALL). */
	public final boolean[] door = new boolean[256];

	/** The floor inside the outer walls, inclusive: 0 or 15 toward a neighbour of the same building. */
	final int x1, x2, z1, z2;
	/** Whether the building goes on past that side. */
	final boolean[] open;
	/** Of the OUT cells, those with something solid in them (the walls round a flight): a room can lean on one. */
	final boolean[] block;
	/** Of the OUT cells, those of the building's outer wall at the inner corner of an L, and what is behind it. */
	private final boolean[] corner = new boolean[256];
	private boolean split;
	final long seed;
	/** What {@link #tie} goes by: the plan's own seed, or for what is to stand alike on every floor the building's. */
	long tied;
	private int rolls;
	int runs;

	private boolean parted;

	/** A wall toward the next chunk on the north and on the west, with an opening two cells wide in its middle. */
	final void partyWalls() {
		parted = true;
		if (open[0])
			for (int x = Math.max(0, x1); x <= Math.min(15, x2); x++)
				edge(x, 0, x == 7 || x == 8);
		if (open[2])
			for (int z = Math.max(0, z1); z <= Math.min(15, z2); z++)
				edge(0, z, z == 7 || z == 8);
	}

	private void edge(int x, int z, boolean gap) {
		int c = at(x, z);
		if (kind[c] == OPEN || kind[c] == HALL)
			kind[c] = gap ? HALL : WALL;
	}

	/** Whether a cell is an opening in a party wall: walked through, and nothing hung or stood in it. */
	public final boolean opening(int x, int z) {
		return parted && (open[0] && z == 0 && (x == 7 || x == 8) || open[2] && x == 0 && (z == 7 || z == 8));
	}

	FloorGrid(int x1, int x2, int z1, int z2, boolean[] open, boolean[] solid, boolean[] block, boolean[] hall,
			long seed) {
		this.x1 = x1;
		this.x2 = x2;
		this.z1 = z1;
		this.z2 = z2;
		this.open = open;
		this.block = block;
		this.seed = seed;
		this.tied = seed;
		java.util.Arrays.fill(roomAt, -1);
		for (int x = Math.max(0, x1); x <= Math.min(15, x2); x++)
			for (int z = Math.max(0, z1); z <= Math.min(15, z2); z++) {
				int c = at(x, z);
				kind[c] = solid[c] ? OUT : hall[c] ? HALL : OPEN;
			}
		// the corner of an L: the building goes on past both sides of it and not past the corner itself, so what is
		// not floor there is the outer wall (with its windows) and the street behind it. An atrium cut in that corner
		// has no wall of its own: it is told by that, and a room beside it builds one
		// (the same of a corner of the building its walls cut across, with neither side of it open)
		for (int corner = 0; corner < 4; corner++) {
			int x = corner < 2 ? Math.max(0, x1) : Math.min(15, x2), z = corner % 2 == 0 ? Math.max(0, z1) : Math.min(15, z2);
			boolean[] before = this.corner.clone();
			if (open[corner % 2] == open[corner < 2 ? 2 : 3] && !spread(x, z))
				System.arraycopy(before, 0, this.corner, 0, 256);
		}
	}

	/** Marks the OUT cells joined to this one; false where they meet floor without a wall between. */
	private boolean spread(int x, int z) {
		if (!inside(x, z) || !in(x, z) || kind[at(x, z)] != OUT || corner[at(x, z)])
			return true;
		corner[at(x, z)] = true;
		boolean walls = true;
		for (int d = 0; d < 4; d++) {
			int nx = x + DX[d], nz = z + DZ[d];
			walls &= !inside(nx, nz) || !in(nx, nz) || kind[at(nx, nz)] == OUT || block[at(x, z)];
			walls &= spread(nx, nz);
		}
		return walls;
	}

	// ---- chance: by the seed and a count, never a shared dice ----------------------------------------------

	/** The next number in [0, 1) of this plan's own. */
	final double roll() {
		return (mix(seed + 0x9E3779B97F4A7C15L * ++rolls) >>> 11) * 0x1.0p-53;
	}

	final int roll(int below) {
		return (int) (roll() * below);
	}

	static long mix(long h) {
		h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
		h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
		return h ^ (h >>> 31);
	}

	/** A small number that belongs to a place, to settle a draw between two that are as good. */
	final double tie(int a, int b, int c) {
		return (mix(tied ^ (a * 7919L + b * 104729L + c * 1299709L)) >>> 11) * 0x1.0p-53 * 0.5;
	}

	// ---- walking --------------------------------------------------------------------------------------------

	static boolean blocks(Item item) {
		return item != null && item.what != What.MAT && item.what != What.WHITEBOARD && item.what != What.STALL_DOOR
				&& item.what != What.DRYER && item.what != What.BOARD;
	}

	/** Whether a cell is floor someone can stand on. */
	final boolean floor(int x, int z) {
		if (!in(x, z))
			return false;
		int c = at(x, z);
		return (kind[c] >= HALL || door[c]) && !blocks(piece[c]);
	}

	/** Whether this cell is in a room, or beside a piece somebody has to get at. */
	public final boolean beside(int x, int z) {
		if (roomAt[at(x, z)] >= 0 || piece[at(x, z)] != null)
			return true;
		for (int d = 0; d < 4; d++)
			if (in(x + DX[d], z + DZ[d]) && piece[at(x + DX[d], z + DZ[d])] != null
					&& piece[at(x + DX[d], z + DZ[d])].what != What.PLANT)
				return true;
		return false;
	}

	/** Whether a cell is open floor nothing has been put on. */
	final boolean free(int x, int z) {
		return in(x, z) && kind[at(x, z)] == OPEN && piece[at(x, z)] == null;
	}

	/** Whether past this cell's side there is a wall: the building's own, a room's, a stairwell's. */
	final boolean walled(int x, int z) {
		if (!inside(x, z))
			return !beyond(x, z);
		int c = at(x, z);
		return kind[c] == WALL && !door[c] || kind[c] == OUT && block[c];
	}

	/**
	 * Whether the wall goes on at both sides of a door in it. A corner of a room that stands on kept floor is left out,
	 * which does not show where two walls meet edge to edge; but a door beside it can be walked round (owner's
	 * screenshot, 2026-12-29: "weird missing wall next to door sometimes").
	 */
	final boolean shutBeside(int x, int z, int side) {
		int ax = side < 2 ? 1 : 0, az = 1 - ax;
		return walled(x - ax, z - az) && walled(x + ax, z + az);
	}

	/** Whether that is the building's outer wall. */
	final boolean outer(int x, int z) {
		return inside(x, z) ? in(x, z) && corner[at(x, z)] : !beyond(x, z);
	}

	final boolean inside(int x, int z) {
		return x >= x1 && x <= x2 && z >= z1 && z <= z2;
	}

	/** Off this chunk, where the building goes on. */
	private boolean beyond(int x, int z) {
		return z < z1 && open[0] || z > z2 && open[1] || x < x1 && open[2] || x > x2 && open[3];
	}

	/**
	 * Every cell that can be walked to from the kept floor. Of a floor that was in pieces before anything stood on it
	 * (the stairs reach from wall to wall), from each piece the building goes on past the edge of too.
	 */
	final boolean[] walk() {
		boolean[] seen = new boolean[256];
		int[] stack = new int[256];
		int n = 0;
		for (int c = 0; c < 256; c++) {
			int x = c / 16, z = c % 16;
			if (kind[c] == HALL && !blocks(piece[c]) && (n == 0 || split && (z == 0 && open[0] || z == 15 && open[1]
					|| x == 0 && open[2] || x == 15 && open[3]))) {
				seen[c] = true;
				stack[n++] = c;
			}
		}
		while (n > 0) {
			int c = stack[--n], x = c / 16, z = c % 16;
			for (int d = 0; d < 4; d++) {
				int nx = x + DX[d], nz = z + DZ[d];
				if (floor(nx, nz) && !seen[at(nx, nz)]) {
					seen[at(nx, nz)] = true;
					stack[n++] = at(nx, nz);
				}
			}
		}
		return seen;
	}

	/** Whether every bit of floor can be walked to, and every seat, shelf, till and cupboard stood at. */
	final boolean sound() {
		boolean[] seen = walk();
		for (int c = 0; c < 256; c++) {
			int x = c / 16, z = c % 16;
			if (floor(x, z) && !seen[c])
				return false;
			if (piece[c] != null && !served(piece[c], seen))
				return false;
		}
		return true;
	}

	/** The cell a room's lamp hangs over: the nearest to its middle with nothing tall in it (a cubicle, a full rack). */
	public final int lampAt(Room room) {
		int best = -1, near = 999;
		for (int x = room.x1; x <= room.x2; x++)
			for (int z = room.z1; z <= room.z2; z++) {
				Item it = in(x, z) ? piece[at(x, z)] : null;
				int away = Math.abs(2 * x - room.x1 - room.x2) + Math.abs(2 * z - room.z1 - room.z2);
				if (in(x, z) && away < near && (it == null || switch (it.what) {
				case DESK, SEAT, TABLE, LOW_TABLE, SOFA, CABINET, SHOP_COUNTER, TILL, MAT -> true;
				default -> false;
				})) {
					near = away;
					best = at(x, z);
				}
			}
		return best < 0 ? at((room.x1 + room.x2) / 2, (room.z1 + room.z2) / 2) : best;
	}

	/** Whether a piece that is used can be got to. */
	final boolean served(Item i, boolean[] seen) {
		switch (i.what) {
		case CABINET, BOOKS -> { // from the floor, or from the chair beside it
			for (int d = 0; d < 4; d++) {
				int nx = i.x + DX[d], nz = i.z + DZ[d];
				if (in(nx, nz) && (seen[at(nx, nz)] || piece[at(nx, nz)] != null && piece[at(nx, nz)].what == What.SEAT))
					return true;
			}
			return false;
		}
		case SEAT, SOFA, COOLER, COPIER, FRIDGE, SINK, STOCK, ROW, STORAGE, LECTERN, PEW, BED_FOOT, RACK, PALLET -> {
			for (int d = 0; d < 4; d++) {
				int nx = i.x + DX[d], nz = i.z + DZ[d];
				if (in(nx, nz) && seen[at(nx, nz)])
					return true;
			}
			return false;
		}
		case WALL_SHELF, TILL, FILING, TOILET, BASIN -> {
			int nx = i.x + DX[i.side], nz = i.z + DZ[i.side];
			return in(nx, nz) && seen[at(nx, nz)];
		}
		default -> {
			return true;
		}
		}
	}

	/** Reserves the shortest way over open floor from a cell to the kept floor. False where there is none. */
	final boolean keepWay(int x, int z) {
		if (!in(x, z) || !(kind[at(x, z)] == OPEN || kind[at(x, z)] == HALL) || blocks(piece[at(x, z)]))
			return false;
		int[] from = new int[256], queue = new int[256];
		java.util.Arrays.fill(from, -2);
		int head = 0, tail = 0;
		queue[tail++] = at(x, z);
		from[at(x, z)] = -1;
		boolean any = false;
		for (int c = 0; c < 256; c++)
			any |= kind[c] == HALL && c != at(x, z);
		while (head < tail) {
			int c = queue[head++];
			if (kind[c] == HALL && c != at(x, z) || !any) {
				for (int k = c; k >= 0; k = from[k])
					kind[k] = HALL;
				return true;
			}
			for (int d = 0; d < 4; d++) {
				int nx = c / 16 + DX[d], nz = c % 16 + DZ[d];
				if (in(nx, nz) && from[at(nx, nz)] == -2 && (kind[at(nx, nz)] == OPEN || kind[at(nx, nz)] == HALL)
						&& !blocks(piece[at(nx, nz)])) {
					from[at(nx, nz)] = c;
					queue[tail++] = at(nx, nz);
				}
			}
		}
		return false;
	}

	/** Builds solid whatever open floor cannot be walked to. */
	final void closePockets() {
		boolean[] seen = walk();
		for (int c = 0; c < 256; c++)
			split |= kind[c] == HALL && !seen[c];
		if (split)
			seen = walk();
		for (int c = 0; c < 256; c++)
			if (kind[c] == OPEN && !seen[c])
				kind[c] = WALL;
	}

	// ---- putting things down, and taking them up again ------------------------------------------------------

	final void put(What what, int x, int z, int side, int run) {
		Item item = new Item(what, x, z, side, run);
		piece[at(x, z)] = item;
		items.add(item);
	}

	/** Takes back everything put down since there were {@code size} pieces. */
	final void undo(int size) {
		while (items.size() > size) {
			Item last = items.remove(items.size() - 1);
			piece[at(last.x, last.z)] = null;
		}
	}

	// ---- rooms ----------------------------------------------------------------------------------------------

	/** What a room is looked for by. Sides are of its floor; {@code windows}: how much an outer wall is worth. */
	record Wanted(String use, int shortFrom, int shortTo, int longFrom, int longTo, double windows, double size) {
	}

	private record Candidate(int x1, int z1, int x2, int z2, double score) {
	}

	/** How a place scores beyond what every room asks; for the planners to say more. */
	double favour(Wanted want, int rx1, int rz1, int rx2, int rz2) {
		return 0;
	}

	/** Puts a room's furniture down, given its door. False: this room will not do. */
	abstract boolean furnish(Room room);

	/** How far down the list of places to go before giving a room up. */
	private static final int TRIES = 24;

	/**
	 * Walls a room off the open floor, with one door onto floor that can be walked to, and furnishes it. The best
	 * place first: against the windows, against walls that stand already, cutting off no floor and leaving no strip
	 * one cell wide. Null where nothing fits.
	 */
	final Room addRoom(Wanted want) {
		int[] sum = new int[17 * 17]; // of cells that are not free
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++)
				sum[(x + 1) * 17 + z + 1] = sum[x * 17 + z + 1] + sum[(x + 1) * 17 + z] - sum[x * 17 + z]
						+ (free(x, z) ? 0 : 1);
		List<Candidate> places = new ArrayList<>();
		for (int w = want.shortFrom; w <= want.longTo; w++)
			for (int d = want.shortFrom; d <= want.longTo; d++) {
				int small = Math.min(w, d), large = Math.max(w, d);
				if (small > want.shortTo || large < want.longFrom)
					continue;
				for (int rx = x1; rx + w - 1 <= x2; rx++)
					for (int rz = z1; rz + d - 1 <= z2; rz++) {
						int ex = rx + w - 1, ez = rz + d - 1;
						if (sum[(ex + 1) * 17 + ez + 1] - sum[rx * 17 + ez + 1] - sum[(ex + 1) * 17 + rz]
								+ sum[rx * 17 + rz] != 0)
							continue;
						double score = place(want, rx, rz, ex, ez);
						if (score > -100)
							places.add(new Candidate(rx, rz, ex, ez, score + tie(rx * 16 + rz, w, d)));
					}
			}
		places.sort((a, b) -> Double.compare(b.score, a.score));
		for (int i = 0; i < places.size() && i < TRIES; i++) {
			Candidate c = places.get(i);
			if (c.score < 0)
				break;
			Room room = tryRoom(new Room(want.use, c.x1, c.z1, c.x2, c.z2));
			if (room != null)
				return room;
		}
		return null;
	}

	/** The worth of a place for a room; under -100: impossible. */
	private double place(Wanted want, int rx1, int rz1, int rx2, int rz2) {
		int windows = 0, standing = 0, built = 0;
		for (int side = 0; side < 4; side++) {
			boolean ns = side < 2;
			for (int k = ns ? rx1 : rz1; k <= (ns ? rx2 : rz2); k++) {
				int x = ns ? k : side == 2 ? rx1 - 1 : rx2 + 1, z = ns ? side == 0 ? rz1 - 1 : rz2 + 1 : k;
				if (outer(x, z)) {
					windows++;
					continue;
				}
				if (!inside(x, z) || kind[at(x, z)] == HALL || kind[at(x, z)] == ROOM || piece[at(x, z)] != null
						|| kind[at(x, z)] == OUT && !block[at(x, z)] || door[at(x, z)])
					return -1000; // no wall can stand there
				if (kind[at(x, z)] == OPEN)
					built++;
				else
					standing++;
			}
		}
		int cells = (rx2 - rx1 + 1) * (rz2 - rz1 + 1);
		return want.windows * windows + 1.5 * standing - 1.0 * built + want.size * cells - 3.0 * strips(rx1, rz1, rx2, rz2)
				+ favour(want, rx1, rz1, rx2, rz2);
	}

	/** How many cells of open floor beside a room built there would be left in a strip one cell wide. */
	private int strips(int rx1, int rz1, int rx2, int rz2) {
		int n = 0;
		for (int x = rx1 - 3; x <= rx2 + 3; x++)
			for (int z = rz1 - 3; z <= rz2 + 3; z++) {
				if (!left(x, z, rx1, rz1, rx2, rz2) || kind[at(x, z)] != OPEN)
					continue;
				boolean wide = false;
				for (int dx = -1; dx <= 0 && !wide; dx++)
					for (int dz = -1; dz <= 0 && !wide; dz++)
						wide = left(x + dx, z + dz, rx1, rz1, rx2, rz2) && left(x + dx + 1, z + dz, rx1, rz1, rx2, rz2)
								&& left(x + dx, z + dz + 1, rx1, rz1, rx2, rz2)
								&& left(x + dx + 1, z + dz + 1, rx1, rz1, rx2, rz2);
				if (!wide)
					n++;
			}
		return n;
	}

	private boolean left(int x, int z, int rx1, int rz1, int rx2, int rz2) {
		return in(x, z) && (kind[at(x, z)] == OPEN || kind[at(x, z)] == HALL)
				&& !(x >= rx1 - 1 && x <= rx2 + 1 && z >= rz1 - 1 && z <= rz2 + 1);
	}

	private Room tryRoom(Room room) {
		byte[] was = kind.clone();
		int size = items.size(), id = rooms.size();
		for (int x = room.x1 - 1; x <= room.x2 + 1; x++)
			for (int z = room.z1 - 1; z <= room.z2 + 1; z++)
				if (in(x, z)) {
					if (room.has(x, z)) {
						kind[at(x, z)] = ROOM;
						roomAt[at(x, z)] = id;
					} else if (kind[at(x, z)] == OPEN && piece[at(x, z)] == null)
						kind[at(x, z)] = WALL;
				}
		// the door: near a corner of the room (the furniture then has the rest of the wall), onto floor that is
		// walked, and not against the building's windows if there is a choice
		List<int[]> doors = new ArrayList<>();
		for (int side = 0; side < 4; side++) {
			boolean ns = side < 2;
			int from = ns ? room.x1 : room.z1, to = ns ? room.x2 : room.z2;
			for (int k = from; k <= to; k++) {
				int x = ns ? k : side == 2 ? room.x1 - 1 : room.x2 + 1, z = ns ? side == 0 ? room.z1 - 1 : room.z2 + 1 : k;
				int ox = x + DX[side], oz = z + DZ[side];
				if (!in(x, z) || kind[at(x, z)] != WALL || door[at(x, z)] || !in(ox, oz)
						|| kind[at(ox, oz)] != HALL && kind[at(ox, oz)] != OPEN || piece[at(ox, oz)] != null
						|| !shutBeside(x, z, side))
					continue;
				int corner = Math.min(k - from, to - k);
				boolean across = outer(ns ? x : room.x1 - 1, ns ? (side == 0 ? room.z2 + 1 : room.z1 - 1) : z)
						|| !ns && outer(side == 2 ? room.x2 + 1 : room.x1 - 1, z);
				doors.add(new int[] { x, z, side, corner * 4 + (across ? 0 : 3) + (kind[at(ox, oz)] == HALL ? 0 : 1),
						(int) (tie(x, z, side) * 100) });
			}
		}
		doors.sort((a, b) -> a[3] != b[3] ? a[3] - b[3] : a[4] - b[4]);
		rooms.add(room);
		for (int[] d : doors) {
			byte[] built = kind.clone();
			room.doorX = d[0];
			room.doorZ = d[1];
			room.doorSide = d[2];
			door[at(d[0], d[1])] = true;
			if (keepWay(d[0] + DX[d[2]], d[1] + DZ[d[2]]) && furnish(room) && sound())
				return room;
			undo(size);
			door[at(d[0], d[1])] = false;
			System.arraycopy(built, 0, kind, 0, 256);
		}
		rooms.remove(id);
		System.arraycopy(was, 0, kind, 0, 256);
		for (int c = 0; c < 256; c++)
			if (roomAt[c] == id)
				roomAt[c] = -1;
		return null;
	}

	/**
	 * A room seen from its door: {@code u} along the door's wall (0 is the door's own end of it), {@code v} out from
	 * the wall across the room from the door ({@code depth - 1} is the row the door opens on).
	 */
	final class View {
		final int width, depth;
		/** The way out through the door; the way along the wall, away from the door's end. */
		final int toDoor, away;
		private final Room room;
		private final boolean ns, flip;

		View(Room room) {
			this.room = room;
			toDoor = room.doorSide;
			ns = toDoor < 2;
			width = ns ? room.x2 - room.x1 + 1 : room.z2 - room.z1 + 1;
			depth = ns ? room.z2 - room.z1 + 1 : room.x2 - room.x1 + 1;
			int k = ns ? room.doorX - room.x1 : room.doorZ - room.z1;
			flip = k > width - 1 - k;
			away = ns ? flip ? 2 : 3 : flip ? 0 : 1;
		}

		/** Where along its wall the door is. */
		int doorU() {
			int k = ns ? room.doorX - room.x1 : room.doorZ - room.z1;
			return flip ? width - 1 - k : k;
		}

		int x(int u, int v) {
			if (ns)
				return flip ? room.x2 - u : room.x1 + u;
			return toDoor == 3 ? room.x1 + v : room.x2 - v;
		}

		int z(int u, int v) {
			if (ns)
				return toDoor == 1 ? room.z1 + v : room.z2 - v;
			return flip ? room.z2 - u : room.z1 + u;
		}

		void set(What what, int u, int v, int side, int run) {
			put(what, x(u, v), z(u, v), side, run);
		}
	}

	// ---- rectangles of open floor ----------------------------------------------------------------------------

	/** The largest rectangle of open floor with nothing on it and not in {@code done}: {x1, z1, x2, z2}, or null. */
	final int[] largestFree(boolean[] done) {
		int best = 0;
		int[] rect = null;
		int[] depth = new int[16];
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				if (z == 0)
					for (int k = 0; k < 16; k++)
						depth[k] = free(x, k) && !done[at(x, k)] ? depth[k] + 1 : 0;
				int low = Integer.MAX_VALUE;
				for (int k = z; k >= 0 && depth[k] > 0; k--) {
					low = Math.min(low, depth[k]);
					int area = low * (z - k + 1);
					// a thin strip is worth less than a block of the same floor
					int worth = area * 4 + Math.min(low, z - k + 1) * 6;
					if (worth > best) {
						best = worth;
						rect = new int[] { x - low + 1, k, x, z };
					}
				}
			}
		return rect;
	}

	// ---- for the harness (never called in the game) ----------------------------------------------------------

	/** The floor of a room with no door, a door onto furniture, and floor or pieces no one can get to. */
	public List<String> faults() {
		List<String> out = new ArrayList<>();
		boolean[] seen = walk();
		for (int c = 0; c < 256; c++) {
			int x = c / 16, z = c % 16;
			if (floor(x, z) && !seen[c])
				out.add("unreachable floor " + x + "," + z);
			if (piece[c] != null && !served(piece[c], seen))
				out.add("cut off " + piece[c].what + " " + x + "," + z);
			if (piece[c] != null && kind[c] != ROOM && kind[c] != OPEN && piece[c].what != What.MAT)
				out.add("on kept floor or in a wall: " + piece[c].what + " " + x + "," + z);
			if (piece[c] != null && piece[c].what == What.PARTITION && !joined(x, z))
				out.add("partition joined to nothing " + x + "," + z);
		}
		for (Room r : rooms) {
			int doors = 0;
			for (int s = 0; s < 2; s++) {
				int d = s == 0 ? r.doorSide : opposite(r.doorSide), nx = r.doorX + DX[d], nz = r.doorZ + DZ[d];
				if (!in(nx, nz) || blocks(piece[at(nx, nz)]))
					out.add("door blocked, " + r.use + " " + r.doorX + "," + r.doorZ);
			}
			if (!shutBeside(r.doorX, r.doorZ, r.doorSide))
				out.add("door that can be walked round, " + r.use + " " + r.doorX + "," + r.doorZ);
			for (int x = r.x1 - 1; x <= r.x2 + 1; x++)
				for (int z = r.z1 - 1; z <= r.z2 + 1; z++)
					if (in(x, z) && !r.has(x, z)) {
						doors += door[at(x, z)] ? 1 : 0;
						boolean corner = (x < r.x1 || x > r.x2) && (z < r.z1 || z > r.z2);
						if (!corner && !walled(x, z) && !door[at(x, z)])
							out.add("hole in the wall of " + r.use + " " + x + "," + z);
					}
			if (doors == 0)
				out.add("no door to " + r.use);
		}
		return out;
	}

	/** Whether a partition's panel runs on to another, or to a wall: one that does not stands as a bare post. */
	final boolean joined(int x, int z) {
		for (int d = 0; d < 4; d++) {
			int nx = x + DX[d], nz = z + DZ[d];
			if (walled(nx, nz) || in(nx, nz) && piece[at(nx, nz)] != null && piece[at(nx, nz)].what == What.PARTITION)
				return true;
		}
		return false;
	}

	private static final String LETTERS = "dcPTbwxpsnfkSh" + "W" + "K$JSgBeV" + "~" + "Fta|/y" + "=LhQ" + "zZl" + "rv";

	/** The plan as text, north up. */
	public String picture() {
		StringBuilder s = new StringBuilder();
		boolean[] seen = walk();
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int c = at(x, z);
				s.append(piece[c] != null ? LETTERS.charAt(piece[c].what.ordinal())
						: door[c] ? 'D'
								: kind[c] == WALL ? '#'
										: kind[c] == OUT ? block[c] ? '%' : inside(x, z) ? '~' : ' '
												: !seen[c] ? '!' : kind[c] == HALL ? ':' : '.');
			}
			s.append('\n');
		}
		return s.toString();
	}
}
