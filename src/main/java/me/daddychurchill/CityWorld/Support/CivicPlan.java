package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

/**
 * One chunk of one storey of a civic building, planned as an office's is (8.2): a school of classrooms, a courthouse
 * round its courtroom, a city hall with a council chamber over its offices, a library of stacks and reading tables.
 *
 * <p>The owner, 2026-12-30: "any other room/build styles in city world that might need a revamp to match what we've
 * done". They stood on the old grid of small cells: two pupils' desks against a blackboard, a judge with one row of
 * chairs a block from the bench, bookshelves scattered over a floor as the dice fell. A fire station's crew sleeps in
 * one room and eats and sits in another; a police station's top floor is a row of cells.
 *
 * <p>A civic building has its stairs in one chunk as a rule: that chunk is its entrance hall (a desk, somewhere to
 * wait, a washroom above), and the others have the floor for a large room each.
 *
 * <p>A warehouse ({@link Use#DEPOT}) is laid as a library is, with racks for its shelves: they were single slabs and
 * boxes in cells three blocks square.
 */
public final class CivicPlan extends OfficePlan {

	public enum Use {
		CITY_HALL, COURT, SCHOOL, LIBRARY, BUNKS, MESS, CELLS, DEPOT,
		/** Goods in the open: rows of pallets where a warehouse has its racks. */
		YARD
	}

	/**
	 * {@code entrance}: a chunk with stairs, or the first; {@code desk}: the
	 * one of those with the desk by the door; {@code large}: how many large rooms (classes,
	 * courts) a chunk of a floor may have; {@code stackAisle}: the walk between two rows of shelves; {@code reading}:
	 * the share of a library's open floor with tables rather than stacks; {@code top}: the building's top floor,
	 * {@code ground} its ground floor; {@code walled}: a wall toward the chunk to the north and to the west, as between two
	 * shops (the loading bay of a store).
	 */
	public record Civic(Use use, boolean entrance, boolean desk, boolean ground, boolean top, int large, int stackAisle,
			double reading, boolean walled) {
	}

	public final Civic civic;
	/** What this chunk of the floor came to have, for whoever counts them. */
	public int classes, courts, stacks, tables, beds, cells;

	private CivicPlan(Shape s, Civic civic) {
		super(s);
		this.civic = civic;
	}

	/** The plan, or null where there is no floor to plan. */
	public static CivicPlan of(Shape shape, Civic civic) {
		if (shape.x2() - shape.x1() < 4 || shape.z2() - shape.z1() < 4)
			return null;
		CivicPlan plan = new CivicPlan(shape, civic);
		return plan.build() ? plan : null;
	}

	@Override
	boolean build() {
		if (civic.walled)
			partyWalls();
		keepWays();
		closePockets();
		int floor = 0;
		for (int c = 0; c < 256; c++)
			floor += kind[c] == OPEN || kind[c] == HALL ? 1 : 0;
		if (floor < 16)
			return false;
		boolean house = civic.use.ordinal() >= Use.BUNKS.ordinal(); // (a station's floors are small: its rooms first)
		if (brief.stalls() > 0 && !house)
			washroom(floor);
		if (civic.desk && civic.ground)
			receptionDesk();
		switch (civic.use) {
		case SCHOOL -> school(floor);
		case COURT -> court(floor);
		case CITY_HALL -> cityHall(floor);
		case LIBRARY -> library();
		case BUNKS -> bunks();
		case MESS -> mess();
		case CELLS -> cells();
		case DEPOT, YARD -> depot();
		}
		for (int i = 0; i < brief.filing(); i++)
			filing();
		if (civic.use != Use.DEPOT && civic.use != Use.YARD) // (no potted plants and photocopiers among the racks)
			small();
		light();
		return true;
	}

	/** Whose name plate stands on the desk of a room ({@link DeskPlates}): lists {@code deskPlates.<kind>}. */
	public String plate(String use) {
		boolean school = civic.use == Use.SCHOOL;
		return switch (use) {
		case "courtroom" -> "judge";
		case "chamber", "executive" -> "mayor";
		case "classroom" -> "teacher";
		default -> civic.use.ordinal() >= Use.BUNKS.ordinal() ? "office" : school ? "school" : civic.use == Use.COURT ? "court" : civic.use == Use.LIBRARY ? "library" : "city_hall";
		};
	}

	// ---- the buildings ----------------------------------------------------------------------------------------

	private void school(int floor) {
		if (civic.entrance)
			offices(1, 1); // the head teacher's, or on a floor above the office of somebody else's
		for (int i = 0; i < civic.large; i++) {
			Room room = addRoom(new Wanted("classroom", 5, 7, 7, 9, 0.8, 0.45));
			if (room == null)
				room = addRoom(new Wanted("classroom", 4, 6, 6, 9, 0.8, 0.45));
			if (room == null)
				break;
			classes++;
		}
		if (civic.entrance && !civic.ground)
			meetingRoom(false); // the staff room
		if (brief.tea() && !civic.ground)
			teaCorner();
		// the rest of the floor: on the ground a dining hall or somewhere to wait, above it shelves
		if (civic.ground && !civic.entrance)
			hall(true, false, 0);
		else
			hall(!civic.ground, false, 1);
	}

	private void court(int floor) {
		if (!civic.entrance || floor >= 90)
			for (int i = 0; i < civic.large; i++) {
				Room room = addRoom(new Wanted("courtroom", 7, 9, 8, 11, 0.5, 0.5));
				if (room == null && courts == 0)
					room = addRoom(new Wanted("courtroom", 6, 8, 7, 11, 0.5, 0.5));
				if (room == null)
					break;
				courts++;
			}
		offices(civic.entrance ? 1 : 2, 2);
		if (civic.entrance && !civic.ground || courts == 0)
			meetingRoom(false); // where the jury goes
		hall(false, true, civic.ground ? 1 : 2);
	}

	private void cityHall(int floor) {
		if (civic.top && !civic.entrance)
			for (int i = 0; i < 1; i++) {
				Room room = addRoom(new Wanted("chamber", 7, 9, 8, 11, 0.6, 0.5));
				if (room == null)
					room = addRoom(new Wanted("chamber", 6, 8, 7, 11, 0.6, 0.5));
				if (room == null)
					break;
				courts++;
			}
		if (civic.top) { // the mayor's own
			Room mayor = addRoom(new Wanted("executive", 4, 6, 5, 7, 2.0, 0.35));
			if (mayor == null)
				addRoom(new Wanted("executive", 4, 5, 4, 5, 2.0, 0.35));
		}
		int size = rooms.size();
		for (int i = 0; i < brief.meetingRooms(); i++)
			meetingRoom(false);
		offices((int) Math.round(brief.privateShare() * floor / 12.0) - (rooms.size() - size), 2);
		if (brief.tea())
			teaCorner();
		if (civic.entrance) {
			hall(false, true, 1);
			return;
		}
		// the first of the open floor is desks; past that somewhere to wait
		if (civic.ground) {
			hall(false, true, 1);
			return;
		}
		boolean[] done = new boolean[256];
		for (int i = 0; i < 6; i++) {
			int[] r = largestFree(done);
			if (r == null || Math.min(r[2] - r[0], r[3] - r[1]) < 1)
				break;
			r = half(r);
			if (i == 1)
				waiting(r);
			else
				fill(r);
			mark(done, r);
		}
	}

	/** Where a crew sleeps: one large room of beds, and what is left of the floor to sit in. */
	private void bunks() {
		for (int i = 0; i < civic.large; i++) {
			Room room = addRoom(new Wanted("dormitory", 5, 7, 6, 10, 0.8, 0.5));
			if (room == null && i == 0)
				room = addRoom(new Wanted("dormitory", 4, 6, 4, 7, 0.8, 0.5));
			if (i == 0 && brief.stalls() > 0)
				washroom(59);
			if (room == null)
				break;
		}
		if (!civic.entrance)
			offices(1, 1);
		hall(false, false, 1);
	}

	/** Where they eat and sit: a kitchen corner, long tables, sofas. */
	private void mess() {
		if (brief.stalls() > 0)
			washroom(59);
		else
			offices(1, 1);
		teaCorner();
		boolean[] done = new boolean[256];
		for (int i = 0; i < 6; i++) {
			int[] r = largestFree(done);
			if (r == null || Math.min(r[2] - r[0], r[3] - r[1]) < 2)
				break;
			if (i == 1 || !tables(r))
				waiting(r);
			mark(done, r);
		}
		against(What.BOOKS, 2, false);
	}

	/** A custody floor: cells with bars toward the walk, a room to question somebody in, desks for whoever watches. */
	private void cells() {
		for (int i = 0; i < civic.large * 3; i++) {
			Room cell = addRoom(new Wanted("cell", 3, 3, 3, 4, 2.5, 0.2));
			if (cell == null)
				break;
			cells++;
		}
		if (brief.stalls() > 0)
			washroom(59);
		else if (addRoom(new Wanted("meeting", 4, 4, 4, 5, 0.4, 0.3)) != null) // to question somebody in
			meetings++;
		int[] r = largestFree(new boolean[256]);
		if (r != null)
			fill(r); // whoever watches them
	}

	/** Offices with a door, {@code most} of them: for the people a civic building is run by. */
	private void offices(int most, int spare) {
		for (int i = 0; i < most; i++) {
			int large = 3 + roll(Math.max(1, spare) + 1);
			Room office = addRoom(new Wanted("private", 3, Math.min(4, large), 3, large, 2.5, 0.2));
			if (office == null)
				office = addRoom(new Wanted("private", 3, 3, 3, 3, 2.5, 0.2));
			if (office == null)
				return;
			privates++;
		}
	}

	/** A library: stacks and reading tables by turns, the larger of what is left to whichever is behind its share. */
	private void library() {
		if (!civic.ground && !civic.entrance)
			meetingRoom(false); // somewhere to talk
		boolean[] done = new boolean[256];
		int read = 0, shelved = 0;
		boolean sat = false, typed = false;
		for (int i = 0; i < 10; i++) {
			int[] r = largestFree(done);
			if (r == null)
				break;
			int w = r[2] - r[0] + 1, d = r[3] - r[1] + 1, cells = w * d;
			if (Math.min(w, d) < 2)
				break;
			// a floor much larger one way than the other is cut in two: half of it stacks and half of it tables
			r = half(r);
			cells = (r[2] - r[0] + 1) * (r[3] - r[1] + 1);
			boolean tablesNow = read + cells * 0.5 < (read + shelved + cells) * civic.reading, laid;
			if (cells < 20 && cells >= 9 && !sat) {
				waiting(r);
				laid = sat = true;
			} else if (tablesNow && !typed && !civic.ground && i > 0) {
				fill(r); // a row of desks with the library's computers
				laid = typed = true;
			} else if (tablesNow)
				laid = tables(r) || stacks(r, What.ROW, 1);
			else
				laid = stacks(r, What.ROW, 1) || tables(r);
			if (!laid)
				fill(r);
			if (tablesNow)
				read += cells;
			else
				shelved += cells;
			mark(done, r);
		}
		against(What.BOOKS, 4 + roll(4), false);
	}

	/**
	 * A warehouse: racks in rows two deep, a walk between one and the next, the floor inside its street doors kept for
	 * what has just come in, and an office.
	 */
	private void depot() {
		if (civic.entrance)
			offices(1, 1);
		boolean[] done = new boolean[256];
		boolean bay = false;
		for (int side = 0; side < 4 && civic.ground; side++) {
			if (shape.entrances()[side] < 0)
				continue;
			int deep = bay ? 2 : 3;
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++)
					if ((side == 0 ? z - z1 : side == 1 ? z2 - z : side == 2 ? x - x1 : x2 - x) < deep)
						done[at(x, z)] = true;
			bay = true;
		}
		for (int i = 0; i < 8; i++) {
			int[] r = largestFree(done);
			if (r == null || Math.min(r[2] - r[0], r[3] - r[1]) < 1)
				break;
			stacks(r, What.RACK, 2);
			mark(done, r);
		}
		against(What.PALLET, bay ? 4 + roll(3) : 1 + roll(2), false);
	}

	/** The first half of a rectangle ten cells long or more; one that is shorter, or narrow, as it is. */
	private static int[] half(int[] r) {
		int w = r[2] - r[0] + 1, d = r[3] - r[1] + 1;
		if (Math.max(w, d) < 10 || Math.min(w, d) < 5)
			return r;
		int[] half = r.clone();
		if (w >= d)
			half[2] = r[0] + w / 2 - 1;
		else
			half[3] = r[1] + d / 2 - 1;
		return half;
	}

	/**
	 * What is left of the floor outside the rooms: somewhere to wait first. {@code dining}: tables to eat or work at;
	 * {@code clerks}: desks past the first of it; {@code books}: shelves along the walls.
	 */
	private void hall(boolean dining, boolean clerks, int books) {
		boolean[] done = new boolean[256];
		boolean sat = false;
		for (int i = 0, n = 0; i < 8; i++) {
			int[] r = largestFree(done);
			if (r == null || Math.min(r[2] - r[0], r[3] - r[1]) < 2)
				break;
			r = half(r);
			if (dining && tables(r)) {
				mark(done, r);
				continue;
			}
			// (a public hall is counters and places to wait by turns; it was one pair of sofas in a chunk of bare floor)
			if (n++ % 2 == 0 && (!clerks || civic.ground || !sat)) {
				waiting(r);
				sat = true;
			} else if (clerks)
				fill(r);
			else
				tables(r);
			mark(done, r);
		}
		against(What.BOOKS, books, false);
		if (!sat || dining)
			against(What.SEAT, 3, true);
	}

	// ---- a room looked at from one of its walls ------------------------------------------------------------------

	/** A room from the wall its front is at: {@code a} along that wall, {@code b} out from it. */
	private final class Front {
		final Room room;
		final int side, wide, deep;
		/** The way someone looks who faces the front; and the way whoever stands at the front looks. */
		final int toFront, toBack;

		Front(Room room, int side) {
			this.room = room;
			this.side = side;
			boolean ns = side < 2;
			wide = ns ? room.x2 - room.x1 + 1 : room.z2 - room.z1 + 1;
			deep = ns ? room.z2 - room.z1 + 1 : room.x2 - room.x1 + 1;
			toFront = side;
			toBack = opposite(side);
		}

		int x(int a, int b) {
			return side < 2 ? room.x1 + a : side == 2 ? room.x1 + b : room.x2 - b;
		}

		int z(int a, int b) {
			return side >= 2 ? room.z1 + a : side == 0 ? room.z1 + b : room.z2 - b;
		}

		/** Which way is along the wall, toward the higher {@code a}. */
		int along() {
			return side < 2 ? 3 : 1;
		}

		boolean clear(int a, int b) {
			return a >= 0 && a < wide && b >= 0 && b < deep && piece[at(x(a, b), z(a, b))] == null && !inDoorway(a, b);
		}

		/** The cell inside the door. */
		boolean inDoorway(int a, int b) {
			return x(a, b) == room.doorX - DX[room.doorSide] && z(a, b) == room.doorZ - DZ[room.doorSide];
		}

		boolean set(What what, int a, int b, int look, int run) {
			if (!clear(a, b))
				return false;
			put(what, x(a, b), z(a, b), look, run);
			return true;
		}

		/** How many cells of the front wall are the building's outer wall, with its windows. */
		int windows() {
			int n = 0;
			for (int a = 0; a < wide; a++)
				n += outer(x(a, 0) + DX[side], z(a, 0) + DZ[side]) ? 1 : 0;
			return n;
		}
	}

	@Override
	boolean furnish(Room room) {
		return switch (room.use) {
		case "classroom" -> best(room, 0);
		case "courtroom" -> best(room, 1);
		case "chamber" -> best(room, 2);
		case "dormitory" -> best(room, 3);
		case "cell" -> cell(room);
		default -> super.furnish(room);
		};
	}

	/** Lays a large room from each of its walls in turn and keeps the one that seats the most, a wall without windows first. */
	private boolean best(Room room, int how) {
		int size = items.size(), run = runs++, bestWorth = 0;
		int[] bestWay = null;
		for (int side = 0; side < 4; side++) {
			Front f = new Front(room, side);
			for (int first = 2; first <= 3; first++)
				for (int turn = 0; turn < 2; turn++) {
					int people = lay(f, how, first, turn == 1, run);
					int worth = people <= 0 ? 0 : people * 4 + f.deep - 2 * f.windows() - (room.doorSide == side ? 6 : 0);
					if (worth > bestWorth && sound()) {
						bestWorth = worth;
						bestWay = new int[] { side, first, turn };
					}
					undo(size);
				}
		}
		if (bestWay == null)
			return false;
		Front f = new Front(room, bestWay[0]);
		int people = lay(f, how, bestWay[1], bestWay[2] == 1, run);
		if (how == 3)
			beds += people;
		else
			seats += people;
		return true;
	}

	private int lay(Front f, int how, int first, boolean turn, int run) {
		return how == 0 ? classroom(f, first, turn, run) : how == 3 ? dormitory(f, first, turn) : court(f, how == 2, first, turn, run);
	}

	/**
	 * Beds with their heads to the front wall, and to the wall across from it where the room is deep enough for a walk
	 * between their feet; a locker beside each head, a table in the middle of a deep one.
	 * {@code first}: 2, a locker by every bed; 3, one between two beds.
	 * How many beds.
	 */
	private int dormitory(Front f, int first, boolean turn) {
		int n = 0;
		for (int row = 0; row < (f.deep >= 6 ? 2 : 1); row++) {
			boolean near = row == 0;
			int head = near ? 0 : f.deep - 1, foot = near ? 1 : f.deep - 2, look = near ? f.toBack : f.toFront;
			for (int k = 0; k < f.wide; k++) {
				int a = turn ? f.wide - 1 - k : k;
				if (first == 2 ? k % 2 == 1 : k % 3 == 1) {
					f.set(What.LOCKER, a, head, look, runs++);
					continue;
				}
				if (!f.clear(a, head) || !f.clear(a, foot))
					continue;
				int run = runs++;
				f.set(What.BED, a, head, look, run);
				f.set(What.BED_FOOT, a, foot, look, run);
				n++;
			}
		}
		// a table in the middle of a deep room, a chair at each end and a walk all round it
		if (n >= 2 && f.deep >= 7 && f.wide >= 5) {
			int size = items.size(), run = runs++, length = Math.min(3, f.wide - 4), from = (f.wide - length) / 2, b = f.deep / 2;
			boolean fits = f.set(What.SEAT, from - 1, b, f.along(), run)
					&& f.set(What.SEAT, from + length, b, opposite(f.along()), run);
			for (int i = 0; i < length; i++)
				fits = fits && f.set(What.TABLE, from + i, b, f.toBack, run);
			if (!fits || !sound())
				undo(size);
		}
		return n >= 2 ? n : 0;
	}

	/** A cell: a bed along the wall across from the bars, or down the side away from the door, and a bucket. */
	private boolean cell(Room room) {
		for (int side = 0; side < 4; side++) {
			Front f = new Front(room, side);
			if (side == room.doorSide)
				continue;
			for (int turn = 0; turn < 2; turn++) {
				int size = items.size(), run = runs++, a = turn == 0 ? 0 : f.wide - 1, b = turn == 0 ? 1 : f.wide - 2;
				int toFoot = turn == 0 ? f.along() : opposite(f.along());
				if (f.set(What.BED, a, 0, toFoot, run) && f.set(What.BED_FOOT, b, 0, toFoot, run)) {
					int far = turn == 0 ? f.wide - 1 : 0;
					if (f.set(What.TOILET, far, 0, f.toBack, run) && sound())
						return true;
				}
				undo(size);
			}
		}
		return false;
	}

	/**
	 * Which files of a row have a desk, the others being walked: every desk beside a walk, as many as can be.
	 * {@code turn}: the pattern from the other end.
	 */
	private static boolean[] files(int wide, boolean turn) {
		boolean[] best = null;
		int most = -1;
		for (int mask = 0; mask < 1 << wide; mask++) {
			boolean fits = true;
			int n = Integer.bitCount(mask), even = 0;
			for (int a = 0; a < wide && fits; a++) {
				boolean desk = (mask >> a & 1) != 0;
				if (desk)
					fits = a > 0 && (mask >> a - 1 & 1) == 0 || a < wide - 1 && (mask >> a + 1 & 1) == 0;
				even += desk == ((mask >> wide - 1 - a & 1) != 0) ? 1 : 0;
			}
			int worth = n * 100 + even;
			if (fits && worth > most) {
				most = worth;
				best = new boolean[wide];
				for (int a = 0; a < wide; a++)
					best[turn ? wide - 1 - a : a] = (mask >> a & 1) != 0;
			}
		}
		return best;
	}

	/**
	 * A class: the board on the front wall, the teacher's desk to one side of it with the teacher's back to the wall,
	 * and rows of pupils' desks facing them, each with a walk beside it. How many pupils it has; 0: it will not do.
	 */
	private int classroom(Front f, int first, boolean turn, int run) {
		if (f.wide < 4 || f.deep < first + 2)
			return 0;
		// the teacher in the corner away from the door
		int seat = turn ? f.wide - 1 : 0, desk = turn ? f.wide - 2 : 1;
		if (!f.set(What.SEAT, seat, 0, f.toBack, run) || !f.set(What.DESK, seat, 1, f.toFront, run))
			return 0;
		if (f.wide >= 6)
			f.set(What.DESK, desk, 1, f.toFront, run);
		int hung = 0;
		for (int k = 0; k < f.wide && hung < 4; k++) {
			int a = turn ? k : f.wide - 1 - k;
			if (k == 0 && f.wide >= 6 || a == seat || !walled(f.x(a, 0) + DX[f.side], f.z(a, 0) + DZ[f.side]) || !f.clear(a, 0))
				continue;
			f.set(What.BOARD, a, 0, f.toBack, run);
			hung++;
		}
		if (hung < 2)
			return 0;
		boolean[] files = files(f.wide, turn);
		int pupils = 0;
		for (int b = first; b + 1 < f.deep; b += 2)
			for (int a = 0; a < f.wide; a++)
				if (files[a] && !(b == 2 && (a == seat || a == desk)) && f.clear(a, b) && f.clear(a, b + 1)) {
					f.set(What.DESK, a, b, f.toBack, run);
					f.set(What.SEAT, a, b + 1, f.toFront, run);
					pupils++;
				}
		return pupils >= 3 ? pupils : 0;
	}

	/**
	 * A court: the judge behind the bench in the middle of the front wall, a stand for witnesses beside it, a desk each
	 * for the two sides, and the public on benches behind a walk with an aisle down the middle; a jury down one side
	 * where there is the width. {@code council}: a council chamber, whose members have the desks and rows of them.
	 */
	private int court(Front f, boolean council, int first, boolean turn, int run) {
		int w = f.wide, d = f.deep;
		if (w < 6 || d < 7)
			return 0;
		int mid = turn ? w / 2 : (w - 1) / 2, people = 0;
		if (!f.set(What.SEAT, mid, 0, f.toBack, run))
			return 0;
		for (int a = mid - 1; a <= mid + 1; a++)
			if (!f.set(What.BAR, a, 1, f.toFront, run))
				return 0;
		if (!council)
			f.set(What.LECTERN, turn ? mid - 2 : mid + 2, 1, f.toFront, run); // (its reader stands beside the judge)
		int row = 3;
		if (council) {
			// two or three rows of members' desks, a walk down the middle
			for (int rows = 0; row + 1 < d - 2 && rows < 3; rows++, row += 2)
				for (int a = 0; a < w; a++) {
					boolean walk = a == mid || w % 2 == 0 && a == w - 1 - mid || w >= 8 && (a == 0 || a == w - 1);
					if (!walk && Math.abs(a - mid) <= 2 + (w % 2 == 0 ? 1 : 0) && f.clear(a, row) && f.clear(a, row + 1)) {
						f.set(What.DESK, a, row, f.toBack, run);
						f.set(What.SEAT, a, row + 1, f.toFront, run);
						people++;
					}
				}
		} else {
			for (int a : new int[] { mid - 2, mid + 2 }) {
				int at = Math.max(0, Math.min(w - 1, a));
				if (!f.clear(at, row) || !f.clear(at, row + 1))
					continue;
				f.set(What.DESK, at, row, f.toBack, run);
				if (w >= 7)
					f.set(What.DESK, at + (a < mid ? 1 : -1), row, f.toBack, run);
				f.set(What.SEAT, at, row + 1, f.toFront, run);
				people++;
			}
			row += 2;
			if (w >= 8) { // the jury, along the wall across from the witness
				int a = turn ? w - 1 : 0;
				for (int b = 1; b <= 3; b++)
					if (walled(f.x(a, b) + DX[turn ? f.along() : opposite(f.along())],
							f.z(a, b) + DZ[turn ? f.along() : opposite(f.along())]))
						people += f.set(What.PEW, a, b, turn ? opposite(f.along()) : f.along(), run) ? 1 : 0;
			}
		}
		// the public: rows of benches, one walk after each (and before the first)
		int sitting = 0;
		for (int b = row + (first == 3 ? 1 : 0); b < d; b += 2)
			for (int a = 0; a < w; a++) {
				boolean walk = a == mid || w % 2 == 0 && a == w - 1 - mid;
				if (!walk && f.clear(a, b)) {
					f.set(What.PEW, a, b, f.toFront, run);
					sitting++;
				}
			}
		if (sitting < 2)
			return 0;
		return people + sitting;
	}

	// ---- on the open floor ----------------------------------------------------------------------------------------

	private void lay(int[] r, boolean alongX, What what, int k, int t, int side, int run) {
		put(what, r[0] + (alongX ? k : t), r[1] + (alongX ? t : k), side, run);
	}

	/**
	 * Long tables with chairs down both sides, a walk between one and the next. False where not one will go in.
	 */
	private boolean tables(int[] r) {
		int size = items.size(), bestSeats = 0;
		int[] way = null;
		for (int pass = 0; pass < 2; pass++) {
			if (pass == 1 && way == null)
				return false;
			for (int turn = 0; turn < 2; turn++)
				for (int from = 0; from < 2; from++)
					for (int end = 0; end < 2; end++) {
						if (pass == 1 && (turn != way[0] || from != way[1] || end != way[2]))
							continue;
						boolean alongX = turn == 0;
						int along = alongX ? r[2] - r[0] + 1 : r[3] - r[1] + 1, across = alongX ? r[3] - r[1] + 1 : r[2] - r[0] + 1;
						int low = alongX ? 0 : 2, high = low + 1, sat = 0;
						int runBase = runs;
						for (int t = from; t + 2 < across; t += 4) {
							// a table four long at most, a walk past each end of it
							for (int k = end; k < along;) {
								int length = Math.min(4, along - k);
								if (along - k == 5 || along - k == 6)
									length = 3;
								if (length < 2)
									break;
								int run = runs++;
								for (int i = k; i < k + length; i++) {
									lay(r, alongX, What.SEAT, i, t, high, run);
									lay(r, alongX, What.TABLE, i, t + 1, low, run);
									lay(r, alongX, What.SEAT, i, t + 2, low, run);
									sat += 2;
								}
								k += length + 1;
							}
						}
						if (pass == 1) {
							seats += sat;
							tables += sat / 2;
							return true;
						}
						if (sat > bestSeats && sound()) {
							bestSeats = sat;
							way = new int[] { turn, from, end };
						}
						undo(size);
						runs = runBase;
					}
		}
		return false;
	}

	/**
	 * Rows of shelves two blocks high with a walk between them; the first against the wall where there is one. The
	 * arrangement with the most shelves that can all be got to. {@code deep}: how many of them back to back. False
	 * where not one row will go in.
	 */
	private boolean stacks(int[] r, What what, int deep) {
		int size = items.size(), most = 0, pitch = deep + civic.stackAisle;
		int[] way = null;
		for (int pass = 0; pass < 2; pass++) {
			if (pass == 1 && way == null)
				return false;
			for (int turn = 0; turn < 2; turn++)
				for (int from = 0; from < pitch; from++)
					for (int ends = 0; ends < 4; ends++) {
						if (pass == 1 && (turn != way[0] || from != way[1] || ends != way[2]))
							continue;
						boolean alongX = turn == 0;
						int along = alongX ? r[2] - r[0] + 1 : r[3] - r[1] + 1, across = alongX ? r[3] - r[1] + 1 : r[2] - r[0] + 1;
						int k1 = ends & 1, k2 = along - 1 - (ends >> 1), n = 0;
						if (k2 - k1 < 1)
							continue;
						// a long row has a way through it in the middle
						int gap = k2 - k1 + 1 > 8 ? (k1 + k2) / 2 : -1;
						for (int t = 0; t < across; t++) {
							if (Math.floorMod(t - from, pitch) >= deep)
								continue;
							int run = runs++;
							for (int k = k1; k <= k2; k++) {
								if (k == gap)
									run = runs++;
								else {
									lay(r, alongX, what, k, t, alongX ? 1 : 3, run);
									n++;
								}
							}
						}
						if (pass == 1) {
							stacks += n;
							return true;
						}
						// (the longer way of the floor is the better way for a row, all else being equal)
						int worth = n * 4 + (along >= across ? 2 : 0);
						if (worth > most && sound()) {
							most = worth;
							way = new int[] { turn, from, ends };
						}
						undo(size);
					}
		}
		return false;
	}
}
