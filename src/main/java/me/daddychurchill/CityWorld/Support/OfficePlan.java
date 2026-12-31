package me.daddychurchill.CityWorld.Support;

import java.util.ArrayList;
import java.util.List;

/**
 * One chunk of one storey of an office building, planned before anything is drawn (8.2): an open floor of desks (a
 * cubicle farm, or benches of free desks), private offices along the windows for the few who have one, a meeting
 * room, a corner to make tea in, a washroom; and at the top of a tall building the bosses' floor: large offices, a
 * boardroom, a reception desk before the stairs.
 *
 * <p>The owner, 2026-12-28: "Offices could do with a mix of open spaces with cubicals 'farms' or free desks and some
 * offices for the few who get their own space. Better offices higher up for the bosses. meeting rooms with long desk
 * and chairs." And having walked them: "theres no bathrooms. Unisex bathroom stalls mixed would be great."
 *
 * <p><b>How a building's chunks agree without a plan of the whole building.</b> They stand open to each other: no
 * chunk builds a wall on its edge but the wall of a room of its own, and each keeps the two middle cells (7 and 8) of
 * an edge the building goes on over, with a way from them to its own stairs. What a floor is (cubicles or free desks)
 * comes from {@link Brief}, which the caller rolls from what the building's chunks share.
 *
 * <p>Order: the kept ways; the rooms, best place first ({@link FloorGrid#addRoom}); a tea corner; then the largest
 * rectangle of open floor left is filled with desks, and the next, until none is worth it ({@link #fill}); last the
 * small things. Nothing stays on the plan that cuts off floor or a seat ({@link FloorGrid#sound}).
 */
public class OfficePlan extends FloorGrid {

	/**
	 * What this floor is to be. {@code cubicles}: partitions between the desks, else free desks. {@code executive}:
	 * the bosses' floor. {@code privateShare}: the share of the floor in private offices, {@code officeLong}: how long
	 * one may be. {@code meetingRooms}: how many in this chunk. {@code tea}: a tea corner. {@code aisle}: the least
	 * width of the walk behind a row of chairs. {@code reception}: a desk facing the stairs on an executive floor.
	 * {@code filing}: how many runs of filing cabinets stand on the open floor. {@code stalls}: the most cubicles its
	 * washroom has (0: no washroom); {@code building}: a number the building's floors share, so that their washrooms
	 * stand over each other.
	 */
	public record Brief(boolean cubicles, boolean executive, double privateShare, int officeLong, int meetingRooms,
			boolean tea, int aisle, boolean reception, int filing, int stalls, long building) {
	}

	/**
	 * {@code x1..x2}, {@code z1..z2}: the floor inside the outer walls, inclusive (0 or 15 toward a neighbour of the
	 * building). {@code open}: whether the building goes on to the north, south, west, east. {@code solid}: cells
	 * that are not this floor's; {@code block}: those of them with a wall in them; {@code hall}: floor to be kept
	 * clear (before the stairs). {@code entrances}: cells inside a street door, or empty.
	 */
	public record Shape(int x1, int x2, int z1, int z2, boolean[] open, boolean[] solid, boolean[] block,
			boolean[] hall, int[] entrances, long seed, Brief brief) {
	}

	final Shape shape;
	final Brief brief;
	/** Where the light goes: cells of the open floor, {@code x * 16 + z}. Rooms are lit in their middle. */
	public final List<Integer> lights = new ArrayList<>();
	public int seats, privates, meetings, stalls;

	OfficePlan(Shape s) {
		super(s.x1, s.x2, s.z1, s.z2, s.open, s.solid, s.block, s.hall, s.seed);
		shape = s;
		brief = s.brief;
	}

	/** The plan, or null where there is no floor to plan. */
	public static OfficePlan of(Shape shape) {
		if (shape.x2 - shape.x1 < 4 || shape.z2 - shape.z1 < 4)
			return null;
		OfficePlan plan = new OfficePlan(shape);
		return plan.build() ? plan : null;
	}

	boolean build() {
		keepWays();
		closePockets();
		int floor = 0;
		for (int c = 0; c < 256; c++)
			floor += kind[c] == OPEN || kind[c] == HALL ? 1 : 0;
		if (floor < 16)
			return false;
		if (brief.stalls > 0)
			washroom(floor);
		if (brief.executive)
			bosses(floor);
		else {
			for (int i = 0; i < brief.meetingRooms; i++)
				meetingRoom(false);
			int target = (int) Math.round(brief.privateShare * floor), taken = 0;
			while (taken < target) {
				// an office of its size if it fits in what the share allows, else the smallest
				int large = Math.max(3, Math.min(brief.officeLong, 3 + roll(brief.officeLong - 1)));
				Room office = addRoom(new Wanted("private", 3, Math.min(4, large), 3, large, 2.5, 0.2));
				if (office == null && large > 3)
					office = addRoom(new Wanted("private", 3, 3, 3, 3, 2.5, 0.2));
				if (office == null)
					break;
				taken += office.cells();
				privates++;
			}
			if (brief.tea)
				teaCorner();
			desks();
		}
		for (int i = 0; i < brief.filing; i++)
			filing();
		small();
		light();
		return true;
	}

	/** The two middle cells of each edge the building goes on over, and each street door, joined to the stairs. */
	void keepWays() {
		boolean any = false;
		for (int c = 0; c < 256; c++)
			any |= kind[c] == HALL;
		List<Integer> ends = new ArrayList<>();
		for (int side = 0; side < 4; side++)
			if (open[side])
				for (int k = 7; k <= 8; k++)
					ends.add(side == 0 ? at(k, 0) : side == 1 ? at(k, 15) : side == 2 ? at(0, k) : at(15, k));
		for (int e : shape.entrances)
			if (e >= 0)
				ends.add(e);
		if (!any && ends.isEmpty()) // no stairs, no door, no neighbour: the middle of the floor
			for (int r = 0; r < 8 && ends.isEmpty(); r++)
				for (int x = 7 - r; x <= 8 + r && ends.isEmpty(); x++)
					for (int z = 7 - r; z <= 8 + r && ends.isEmpty(); z++)
						if (free(x, z))
							ends.add(at(x, z));
		for (int e : ends)
			keepWay(e / 16, e % 16);
	}

	// ---- rooms ----------------------------------------------------------------------------------------------

	boolean meetingRoom(boolean board) {
		Room room = board ? addRoom(new Wanted("boardroom", 5, 6, 6, 9, 1.0, 0.5)) : null;
		if (room == null)
			room = addRoom(new Wanted(board ? "boardroom" : "meeting", 5, 5, 5, board ? 8 : 6, 0.4, 0.1));
		if (room == null)
			room = addRoom(new Wanted("meeting", 4, 4, 4, 5, 0.4, 0.3));
		if (room != null)
			meetings++;
		return room != null;
	}

	/** The bosses' floor: a boardroom, a desk before the stairs, large offices, and somewhere to wait. */
	void bosses(int floor) {
		meetingRoom(true);
		if (brief.reception)
			receptionDesk();
		int offices = 0, taken = 0;
		while (taken < floor * brief.privateShare) {
			Room office = addRoom(new Wanted("executive", 4, 6, 5, 7, 2.0, 0.35));
			if (office == null)
				office = addRoom(new Wanted("executive", 4, 5, 4, 5, 2.0, 0.35));
			if (office == null && offices == 0)
				office = addRoom(new Wanted("private", 3, 4, 3, 5, 2.0, 0.35));
			if (office == null)
				break;
			taken += office.cells();
			offices++;
			privates++;
		}
		if (brief.tea)
			teaCorner();
		boolean[] done = new boolean[256];
		for (int i = 0; i < 6; i++) {
			int[] r = largestFree(done);
			if (r == null || r[2] - r[0] < 2 || r[3] - r[1] < 2)
				break;
			// somewhere to wait, and past that desks for the people who work for them
			if (i % 2 == 0)
				waiting(r);
			else
				fill(r);
			mark(done, r);
		}
	}

	static void mark(boolean[] done, int[] r) {
		for (int x = r[0]; x <= r[2]; x++)
			for (int z = r[1]; z <= r[3]; z++)
				done[at(x, z)] = true;
	}

	@Override
	boolean furnish(Room room) {
		View v = new View(room);
		return switch (room.use) {
		case "meeting", "boardroom" -> meetingTable(room);
		case "washroom" -> cubicles(room);
		default -> office(v, room.use.equals("executive"));
		};
	}

	/**
	 * Someone's own office: the desk between the door and them, facing it, a chair before it for a visitor, a
	 * cabinet behind. The column the door opens on is walked to the far wall, so the chair behind the desk is got to.
	 */
	boolean office(View v, boolean boss) {
		int free = v.doorU();
		// the side of the way in with the room for a desk
		if (v.width - 1 - free < 2)
			return false;
		int in = v.toDoor, back = opposite(in), first = free + 1, last = v.width - 1, wide = last - first + 1;
		int desk = Math.min(boss ? 3 : 2, wide), run = runs++;
		int row = v.depth >= 6 ? 2 : 1;
		for (int k = 0; k < desk; k++)
			v.set(What.DESK, first + k, row, back, run);
		v.set(What.SEAT, first + (desk - 1) / 2, row - 1, in, run);
		if (row + 1 < v.depth) {
			int call = first + (wide >= 2 && desk >= 2 ? 1 : 0);
			v.set(What.SEAT, call, row + 1, back, run);
			if (boss && desk >= 3)
				v.set(What.SEAT, call - 1, row + 1, back, run);
		}
		// behind the desk, out of the way of the chair: the cabinet, and in a boss's office books beside it. With the
		// desk right before it, it opens to the chair instead (the owner: "better facing the chair than the desk")
		int cabinet = last;
		if (cabinet > first + (desk - 1) / 2)
			v.set(!boss && roll() < 0.5 ? What.FILING : What.CABINET, cabinet, 0, behindDesk(v, cabinet), run);
		if (boss && cabinet - 1 > first + (desk - 1) / 2)
			v.set(What.BOOKS, cabinet - 1, 0, behindDesk(v, cabinet - 1), run);
		int size = items.size();
		if (boss && v.depth >= 5 && v.width >= 4) {
			// a sofa along the wall across from the way in, near the door
			int n = Math.min(3, v.depth - row - 3);
			for (int k = 0; k < n; k++)
				v.set(What.SOFA, last, v.depth - 1 - k, opposite(v.away), run);
			if (n > 0 && !sound())
				undo(size);
		}
		size = items.size();
		if (v.depth >= 4 && piece[at(v.x(last, v.depth - 1), v.z(last, v.depth - 1))] == null) {
			v.set(What.PLANT, last, v.depth - 1, in, run);
			if (!sound())
				undo(size);
		}
		return true;
	}

	/** Which way a cupboard against the wall behind a desk opens: into the room, or along the wall to the chair. */
	private int behindDesk(View v, int u) {
		return blocks(piece[at(v.x(u, 1), v.z(u, 1))]) ? opposite(v.away) : v.toDoor;
	}

	/**
	 * One washroom for everyone: a row of cubicles, each with a door of its own, and basins. The same place on every
	 * floor where it can be, away from the windows, and its size by what the floor has to spare.
	 */
	void washroom(int floor) {
		tied = brief.building;
		Room room = null;
		int most = Math.min(brief.stalls, floor >= 100 ? 9 : floor >= 60 ? 2 : 1);
		for (int n = most; n >= 1 && room == null; n--) {
			wanted = n;
			// the basins across the room from the cubicles; or, in one three deep, at the end of their row
			if (n > 1)
				room = addRoom(new Wanted("washroom", Math.min(4, 2 * n - 1), 4, Math.max(4, 2 * n - 1), Math.max(4, 2 * n - 1), 0, 0));
			if (room == null)
				room = addRoom(new Wanted("washroom", 3, 3, 2 * n + 1, 2 * n + 1, 0, 0));
		}
		tied = seed;
	}

	private int wanted;

	@Override
	double favour(Wanted want, int rx1, int rz1, int rx2, int rz2) {
		if (!want.use().equals("washroom"))
			return 0;
		// not at the windows if there is another place, and never given up for a poor one
		int windows = 0;
		for (int x = rx1; x <= rx2; x++)
			windows += (outer(x, rz1 - 1) ? 1 : 0) + (outer(x, rz2 + 1) ? 1 : 0);
		for (int z = rz1; z <= rz2; z++)
			windows += (outer(rx1 - 1, z) ? 1 : 0) + (outer(rx2 + 1, z) ? 1 : 0);
		return 40 - 1.0 * windows;
	}

	/**
	 * The washroom's row of cubicles, one wide and two deep, a panel's cell between each two: against the wall across
	 * from the door, or down the side away from a door at the end of the row. A door stands on the outer edge of a
	 * cubicle's second cell, so the row has one flat front, and the walk runs along it.
	 */
	private boolean cubicles(Room room) {
		View v = new View(room);
		for (int way = 0; way < 2; way++) {
			boolean across = way == 0;
			int along = across ? v.width : v.depth, deep = across ? v.depth : v.width;
			if (deep < 3 || !across && v.doorU() != 0)
				continue;
			boolean opposite = deep > 3; // the basins across the walk
			int n = opposite ? (along + 1) / 2 : (along - 1) / 2;
			if (n < wanted)
				continue;
			int run = runs++, out = across ? v.toDoor : opposite(v.away);
			int columns = opposite ? along : 2 * n;
			for (int a = 0; a < columns; a++) {
				if (a % 2 == 1) {
					row(v, across, What.STALL_PANEL, a, 0, out, run);
					row(v, across, What.STALL_PANEL, a, 1, out, run);
				} else {
					row(v, across, What.TOILET, a, 0, out, run);
					row(v, across, What.STALL_DOOR, a, 1, out, run);
				}
			}
			// and a hand dryer on the wall: beside the basins across the walk, or at the walk's end by those in the row
			// (never at the end of a walk with a cubicle there: it hangs into the way to the door)
			int end = along - 1, t = 2;
			if (opposite) {
				int basins = Math.max(1, (n + 1) / 2);
				end = -1;
				for (int a = along - 1; a >= 0 && end < 0; a--)
					if (across && a == v.doorU())
						continue;
					else if (basins > 0 && a > 0) {
						row(v, across, What.BASIN, a, deep - 1, opposite(out), run);
						basins--;
					} else
						end = a;
				t = deep - 1;
			} else
				for (int a = columns; a < along; a++)
					row(v, across, What.BASIN, a, 0, out, run);
			stalls = n;
			if (end < 0)
				return true;
			int x = across ? v.x(end, t) : v.x(deep - 1 - t, along - 1 - end), z = across ? v.z(end, t) : v.z(deep - 1 - t, along - 1 - end);
			int beyond = opposite ? out : across ? v.away : opposite(v.toDoor);
			if (piece[at(x, z)] == null && walled(x + DX[beyond], z + DZ[beyond]) && !outer(x + DX[beyond], z + DZ[beyond]))
				put(What.DRYER, x, z, opposite(beyond), run);
			return true;
		}
		return false;
	}

	/** A piece of the washroom: {@code a} along the row of cubicles from the door's end, {@code t} out from their backs. */
	private void row(View v, boolean across, What what, int a, int t, int side, int run) {
		if (across)
			v.set(what, a, t, side, run);
		else
			v.set(what, v.width - 1 - t, v.depth - 1 - a, side, run);
	}

	/** Two or three filing cabinets side by side against a wall, one where there is no room for two. */
	void filing() {
		List<double[]> places = new ArrayList<>();
		for (int side = 0; side < 4; side++) // the wall they stand against
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++) {
					double worth = tie(x, z, 60 + side) * 2;
					for (int k = 0; k < 3; k++) {
						int cx = x + (side < 2 ? k : 0), cz = z + (side < 2 ? 0 : k), wx = cx + DX[side], wz = cz + DZ[side];
						if (!free(cx, cz) || !walled(wx, wz) || !floor(cx - DX[side], cz - DZ[side]) || besideDoor(cx, cz))
							break;
						// not under the windows, if a wall inside will do
						worth += outer(wx, wz) ? 0.7 : 2;
						places.add(new double[] { worth, x, z, side, k + 1 });
					}
				}
		places.sort((a, b) -> Double.compare(b[0], a[0]));
		int run = runs++, size = items.size();
		for (int i = 0; i < places.size() && i < 40; i++) {
			double[] p = places.get(i);
			for (int k = 0; k < p[4]; k++)
				put(What.FILING, (int) p[1] + (p[3] < 2 ? k : 0), (int) p[2] + (p[3] < 2 ? 0 : k), opposite((int) p[3]), run);
			if (sound())
				return;
			undo(size);
		}
	}

	boolean besideDoor(int x, int z) {
		for (int d = 0; d < 4; d++)
			if (in(x + DX[d], z + DZ[d]) && door[at(x + DX[d], z + DZ[d])])
				return true;
		return false;
	}

	/**
	 * A long table down the middle of the room with chairs on both sides, floor all round them, and a whiteboard on
	 * the wall at one end. In a room four cells wide the far chairs stand against the wall, two at most: a third
	 * between them could not be got to.
	 */
	private boolean meetingTable(Room room) {
		int w = room.x2 - room.x1 + 1, d = room.z2 - room.z1 + 1;
		boolean alongX = w > d || w == d && (room.doorSide == 0 || room.doorSide == 1);
		int along = alongX ? w : d, across = alongX ? d : w, run = runs++;
		int low = alongX ? 0 : 2, high = low + 1; // the sides across the table
		int tableFrom, tableTo;
		boolean wallLow = false, narrow = across == 4;
		if (narrow) {
			// the walk goes on the door's side of the table
			wallLow = room.doorSide == high || room.doorSide != low && (alongX ? room.doorZ - room.z1 : room.doorX - room.x1) >= 2;
			tableFrom = tableTo = wallLow ? 1 : 2;
		} else {
			tableFrom = 2;
			tableTo = across - 3;
		}
		for (int k = 1; k <= along - 2; k++) {
			for (int t = tableFrom; t <= tableTo; t++)
				set(room, alongX, What.TABLE, k, t, low, run);
			boolean end = k == 1 || k == along - 2;
			if (!narrow || !wallLow || end)
				set(room, alongX, What.SEAT, k, tableFrom - 1, high, run);
			else
				set(room, alongX, What.CABINET, k, 0, high, run);
			if (!narrow || wallLow || end)
				set(room, alongX, What.SEAT, k, tableTo + 1, low, run);
			else
				set(room, alongX, What.CABINET, k, along(across), low, run);
		}
		// the whiteboard, two wide where there is wall for it: at the head of the table, on an end wall that is not the
		// building's (there are windows in that)
		for (int end = 0, hung = 0; end < 2 && hung == 0; end++) {
			int k = end == 0 ? 0 : along - 1, first = -9, side = alongX ? end == 0 ? 2 : 3 : end == 0 ? 0 : 1;
			for (int t : new int[] { tableFrom, tableFrom + 1, tableFrom - 1 }) {
				int x = room.x1 + (alongX ? k : t), z = room.z1 + (alongX ? t : k);
				int wx = x + DX[side], wz = z + DZ[side];
				boolean byDoor = Math.abs(room.doorX - x) + Math.abs(room.doorZ - z) == 1;
				if (hung == 2 || hung == 1 && Math.abs(t - first) != 1 || t < 0 || t >= across || outer(wx, wz) || !walled(wx, wz) || byDoor
						|| piece[at(x, z)] != null)
					continue;
				put(What.WHITEBOARD, x, z, opposite(side), run);
				if (hung++ == 0)
					first = t;
			}
		}
		return true;
	}

	private static int along(int across) {
		return across - 1;
	}

	private void set(Room room, boolean alongX, What what, int k, int t, int side, int run) {
		put(what, room.x1 + (alongX ? k : t), room.z1 + (alongX ? t : k), side, run);
	}

	// ---- on the open floor ----------------------------------------------------------------------------------

	/** Two or three cells of desk facing the kept floor before the stairs, someone behind it. */
	/** The run of the desk before the stairs; -1 where there is none. */
	public int reception = -1;

	void receptionDesk() {
		int[] best = null;
		double most = 0;
		int size = items.size();
		for (int side = 0; side < 4; side++) // which way the desk looks: toward the stairs
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++)
					for (int wide = 3; wide >= 2; wide--) {
						int[] c = { x, z, side, wide };
						if (!receptionAt(c))
							continue;
						double worth = wide * 2 - 3 * Math.abs(3 - toHall(x + DX[side], z + DZ[side], side))
								+ tie(x, z, side * 4 + wide);
						// a wall behind the chair
						int bx = x + (side < 2 ? wide / 2 : 0) - 2 * DX[side], bz = z + (side < 2 ? 0 : wide / 2) - 2 * DZ[side];
						worth += walled(bx, bz) ? 2 : 0;
						if (best == null || worth > most) {
							best = c;
							most = worth;
						}
					}
		if (best == null)
			return;
		int run = runs++;
		boolean ns = best[2] < 2;
		for (int k = 0; k < best[3]; k++)
			put(What.DESK, best[0] + (ns ? k : 0), best[1] + (ns ? 0 : k), opposite(best[2]), run);
		int mid = best[3] / 2;
		put(What.SEAT, best[0] + (ns ? mid : 0) - DX[best[2]], best[1] + (ns ? 0 : mid) - DZ[best[2]], best[2], run);
		if (!sound())
			undo(size);
		else
			reception = run;
	}

	private boolean receptionAt(int[] c) {
		boolean ns = c[2] < 2;
		for (int k = -1; k <= c[3]; k++)
			for (int d = -1; d <= 1; d++) {
				int x = c[0] + (ns ? k : 0) - d * DX[c[2]], z = c[1] + (ns ? 0 : k) - d * DZ[c[2]];
				if (k >= 0 && k < c[3] ? !free(x, z) && !(d == -1 && floor(x, z)) : !floor(x, z) && !walled(x, z))
					return false;
			}
		return true;
	}

	/** Cells of open floor from there to kept floor, straight on; 9 when it is not met. */
	private int toHall(int x, int z, int side) {
		for (int k = 1; k < 9; k++, x += DX[side], z += DZ[side]) {
			if (!floor(x, z))
				return 9;
			if (kind[at(x, z)] == HALL)
				return k;
		}
		return 9;
	}

	/** Two sofas across a low table, a plant beside one. */
	void waiting(int[] r) {
		int w = r[2] - r[0] + 1, d = r[3] - r[1] + 1, run = runs++, size = items.size();
		boolean alongX = w >= d;
		int along = alongX ? w : d, across = alongX ? d : w;
		if (across < 3)
			return;
		int long_ = Math.min(3, along - (along >= 5 ? 2 : 0)), from = (along - long_) / 2, t = Math.max(0, (across - 3) / 2);
		for (int k = 0; k < long_; k++) {
			spot(r, alongX, What.SOFA, from + k, t, alongX ? 1 : 3, run);
			spot(r, alongX, What.SOFA, from + k, t + 2, alongX ? 0 : 2, run);
		}
		spot(r, alongX, What.LOW_TABLE, from + long_ / 2, t + 1, 0, run);
		if (!sound())
			undo(size);
	}

	private void spot(int[] r, boolean alongX, What what, int k, int t, int side, int run) {
		put(what, r[0] + (alongX ? k : t), r[1] + (alongX ? t : k), side, run);
	}

	/** A run of kitchen along a wall (a fridge, a worktop, a sink), and a small table with two chairs before it. */
	void teaCorner() {
		int[] best = null;
		double most = 0;
		int size = items.size();
		for (int side = 0; side < 4; side++) // the wall it stands against
			for (int x = x1; x <= x2; x++)
				for (int z = z1; z <= z2; z++) {
					boolean ns = side < 2, fits = true;
					double worth = tie(x, z, side) * 2;
					for (int k = 0; k < 3 && fits; k++) {
						int cx = x + (ns ? k : 0), cz = z + (ns ? 0 : k);
						fits = free(cx, cz) && walled(cx + DX[side], cz + DZ[side]) && free(cx - DX[side], cz - DZ[side])
								&& !door[at(Math.max(0, Math.min(15, cx + DX[side])), Math.max(0, Math.min(15, cz + DZ[side])))];
						// not under the windows, if a wall inside will do
						worth -= outer(cx + DX[side], cz + DZ[side]) ? 1 : 0;
					}
					if (!fits)
						continue;
					int bx = x + (ns ? -1 : 0), bz = z + (ns ? 0 : -1), ex = x + (ns ? 3 : 0), ez = z + (ns ? 0 : 3);
					worth += (walled(bx, bz) ? 1 : 0) + (walled(ex, ez) ? 1 : 0);
					if (best == null || worth > most) {
						best = new int[] { x, z, side };
						most = worth;
					}
				}
		if (best == null)
			return;
		int run = runs++, side = best[2], out = opposite(side);
		boolean ns = side < 2;
		What[] row = { What.FRIDGE, What.COUNTER, What.SINK };
		boolean turn = roll() < 0.5;
		for (int k = 0; k < 3; k++)
			put(row[turn ? 2 - k : k], best[0] + (ns ? k : 0), best[1] + (ns ? 0 : k), out, run);
		if (!sound()) {
			undo(size);
			return;
		}
		int kept = items.size();
		// the table, two cells out from the run, a chair at each end of it
		int tx = best[0] + (ns ? 1 : 0) + 2 * DX[out], tz = best[1] + (ns ? 0 : 1) + 2 * DZ[out];
		int ax = tx - (ns ? 1 : 0), az = tz - (ns ? 0 : 1), cx = tx + (ns ? 1 : 0), cz = tz + (ns ? 0 : 1);
		if (free(tx, tz) && free(ax, az) && free(cx, cz)) {
			put(What.LOW_TABLE, tx, tz, out, run);
			put(What.SEAT, ax, az, ns ? 3 : 1, run);
			put(What.SEAT, cx, cz, ns ? 2 : 0, run);
			if (!sound())
				undo(kept);
		}
	}

	/** Fills the open floor with desks, the largest rectangle first. */
	void desks() {
		boolean[] done = new boolean[256];
		for (int i = 0; i < 12; i++) {
			int[] r = largestFree(done);
			if (r == null || Math.max(r[2] - r[0], r[3] - r[1]) < 1)
				break;
			fill(r);
			mark(done, r);
		}
	}

	/** One way to lay desks in a rectangle: lanes across it, {@code rowsAlongX}, a walk left at one end or none. */
	private record Layout(boolean rowsAlongX, String lanes, int cross, double worth) {
	}

	/**
	 * Lays rows of desks in a rectangle: benches (a row of desks each side of a line, back to back) with a walk
	 * behind each row of chairs, or a single row against a wall. Every way that fits is counted (rows either way, a
	 * walk across either end); the one with the most seats that can all be got to is taken.
	 */
	void fill(int[] r) {
		List<Layout> ways = new ArrayList<>();
		for (int turn = 0; turn < 2; turn++) {
			boolean alongX = turn == 0;
			int across = alongX ? r[3] - r[1] + 1 : r[2] - r[0] + 1, along = alongX ? r[2] - r[0] + 1 : r[3] - r[1] + 1;
			boolean wallLow = side(r, alongX ? 0 : 2, true), wallHigh = side(r, alongX ? 1 : 3, true);
			boolean walkLow = side(r, alongX ? 0 : 2, false), walkHigh = side(r, alongX ? 1 : 3, false);
			List<String> found = new ArrayList<>();
			lanes("", across, wallLow, wallHigh, walkLow, walkHigh, found);
			for (String lanes : found)
				for (int cross = 0; cross < 3; cross++) { // 0 none, 1 at the low end, 2 at the high end
					int length = along - (cross == 0 ? 0 : 1);
					if (length < 1)
						continue;
					int rows = 0;
					for (int i = 0; i < lanes.length(); i++)
						rows += lanes.charAt(i) == 'd' ? 1 : 0;
					ways.add(new Layout(alongX, lanes, cross,
							rows * people(length) + 0.4 * tie(turn, cross, lanes.hashCode())));
				}
		}
		ways.sort((a, b) -> Double.compare(b.worth, a.worth));
		int size = items.size(), before = seats;
		for (int i = 0; i < ways.size() && i < 60; i++) {
			if (ways.get(i).worth < 1)
				break;
			if (lay(r, ways.get(i)) && sound())
				return;
			undo(size);
			seats = before;
		}
	}

	/** How many sit along a row that long: one to two cells of free desk, one to a bay of cubicle. */
	private int people(int length) {
		return brief.cubicles && !brief.executive ? Math.max(length >= 2 ? 1 : 0, (length + 1) / 3) : (length + 1) / 2;
	}

	/** Whether every cell along one side of a rectangle is wall, or every one floor that is walked. */
	private boolean side(int[] r, int side, boolean wall) {
		boolean ns = side < 2;
		for (int k = ns ? r[0] : r[1]; k <= (ns ? r[2] : r[3]); k++) {
			int x = ns ? k : side == 2 ? r[0] - 1 : r[2] + 1, z = ns ? side == 0 ? r[1] - 1 : r[3] + 1 : k;
			if (wall ? !walled(x, z) : !(in(x, z) && kind[at(x, z)] == HALL))
				return false;
		}
		return true;
	}

	/**
	 * Every way to divide {@code left} lanes: {@code d} desks, {@code s} the chairs at them, {@code p} the partition
	 * down the middle of a cubicle bench, {@code a} floor to walk. A row of chairs has a walk behind it (or the
	 * side of the rectangle, where that is walked); a single row of desks stands against a wall.
	 */
	private void lanes(String so, int left, boolean wallLow, boolean wallHigh, boolean walkLow, boolean walkHigh,
			List<String> found) {
		if (found.size() > 400)
			return;
		boolean start = so.isEmpty();
		char last = start ? walkLow ? 'a' : '|' : so.charAt(so.length() - 1);
		if (left == 0) {
			if (so.indexOf('d') >= 0 && (last != 's' || walkHigh))
				found.add(so);
			return;
		}
		String gap = "a".repeat(brief.aisle);
		boolean walk = last == 'a';
		if (last == 's') {
			// the walk behind the chairs, as wide as asked where there is room
			String take = left >= brief.aisle ? gap : "a".repeat(left);
			lanes(so + take, left - take.length(), wallLow, wallHigh, walkLow, walkHigh, found);
			return;
		}
		lanes(so + "a", left - 1, wallLow, wallHigh, walkLow, walkHigh, found);
		if (start && wallLow && left >= 2)
			lanes("ds", left - 2, wallLow, wallHigh, walkLow, walkHigh, found);
		if (walk && wallHigh && left == 2)
			lanes(so + "sd", 0, wallLow, wallHigh, walkLow, walkHigh, found);
		String bench = brief.cubicles ? "sdpds" : "sdds";
		if (walk && left >= bench.length())
			lanes(so + bench, left - bench.length(), wallLow, wallHigh, walkLow, walkHigh, found);
	}

	/** Lays one way. False where a cell of it is not free. */
	private boolean lay(int[] r, Layout way) {
		boolean x = way.rowsAlongX;
		int along = x ? r[2] - r[0] + 1 : r[3] - r[1] + 1;
		int from = way.cross == 1 ? 1 : 0, to = along - 1 - (way.cross == 2 ? 1 : 0);
		// a long row is broken in the middle by a walk through it
		List<int[]> parts = new ArrayList<>();
		if (to - from + 1 > 9) {
			int gap = (from + to) / 2;
			parts.add(new int[] { from, gap - 1 });
			parts.add(new int[] { gap + 1, to });
		} else
			parts.add(new int[] { from, to });
		int low = x ? 0 : 2, high = low + 1; // the way a sitter on the low side of a desk looks is high
		int bench = 0;
		for (int t = 0; t < way.lanes.length(); t++) {
			char lane = way.lanes.charAt(t);
			if (lane == 'a')
				continue;
			boolean first = t == 0 || way.lanes.charAt(t - 1) == 'a';
			if (first)
				bench = runs++;
			for (int[] part : parts) {
				int run = bench * 8 + parts.indexOf(part);
				if (!lane(r, x, t, lane, way.lanes, part, low, high, run))
					return false;
			}
		}
		runs = Math.max(runs, bench * 8 + 8);
		return true;
	}

	private boolean lane(int[] r, boolean x, int t, char lane, String lanes, int[] part, int low, int high, int run) {
		// whether the chairs of this row are on its high side
		boolean chairsHigh = lane == 'd' && t + 1 < lanes.length() && lanes.charAt(t + 1) == 's';
		boolean chairsLow = lane == 's' && t + 1 < lanes.length() && lanes.charAt(t + 1) == 'd';
		int length = part[1] - part[0] + 1;
		boolean[] seat = new boolean[length], screen = new boolean[length];
		bays(r, x, part, seat, screen);
		for (int k = 0; k < length; k++) {
			int cx = x ? r[0] + part[0] + k : r[0] + t, cz = x ? r[1] + t : r[1] + part[0] + k;
			switch (lane) {
			case 'd' -> {
				// between two people the partition stands in the row itself, in a desk's place (left out by a window
				// once, it stood alone among the chairs: the owner's "unconnected partitions", 2026-12-28)
				if (!put(screen[k] ? What.PARTITION : What.DESK, cx, cz, chairsHigh ? high : low, run, true))
					return false;
			}
			case 'p' -> {
				if (!put(What.PARTITION, cx, cz, high, run, true))
					return false;
			}
			default -> {
				if (screen[k]) {
					if (!put(What.PARTITION, cx, cz, high, run, true))
						return false;
				} else if (seat[k]) {
					if (!put(What.SEAT, cx, cz, chairsLow ? high : low, run, true))
						return false;
					seats++;
				}
			}
			}
		}
		return true;
	}

	private boolean put(What what, int x, int z, int side, int run, boolean check) {
		if (check && !free(x, z))
			return false;
		put(what, x, z, side, run);
		return true;
	}

	/** Where along a row the chairs go and, in a cubicle farm, the partitions between one person and the next. */
	private void bays(int[] r, boolean x, int[] part, boolean[] seat, boolean[] screen) {
		int n = seat.length;
		if (!brief.cubicles) {
			for (int k = 0; k < n; k += 2)
				seat[k] = true;
			return;
		}
		// a screen at an end that is open, none where a wall closes the row
		int lx = x ? r[0] + part[0] - 1 : r[0], lz = x ? r[1] : r[1] + part[0] - 1;
		int hx = x ? r[0] + part[1] + 1 : r[0], hz = x ? r[1] : r[1] + part[1] + 1;
		// (but not at the cost of someone's place)
		int from = 0, to = n - 1, most = (n + 1) / 3;
		if (!walled(lx, lz) && n >= 3 && (to - from + 1) / 3 >= most)
			screen[from++] = true;
		if (!walled(hx, hz) && to - from >= 2 && (to - from + 1) / 3 >= most)
			screen[to--] = true;
		int inner = to - from + 1, count = Math.max(1, (inner + 1) / 3), spare = inner - (3 * count - 1);
		int k = from;
		for (int b = 0; b < count; b++) {
			int wide = 2 + (b < spare ? 1 : 0);
			if (inner < 2)
				wide = inner;
			seat[Math.min(k + (wide - 1) / 2, to)] = true;
			k += wide;
			if (b < count - 1 && k <= to)
				screen[k++] = true;
		}
	}

	// ---- the small things -----------------------------------------------------------------------------------

	/** A water cooler, a photocopier and a few plants against walls, where they are in no one's way. */
	void small() {
		against(What.COOLER, 1, true);
		if (!brief.executive)
			against(What.COPIER, 1, true);
		against(What.PLANT, 2 + roll(2), false);
	}

	void against(What what, int count, boolean nearHall) {
		List<double[]> spots = new ArrayList<>();
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++) {
				if (!free(x, z))
					continue;
				int wall = -1, walls = 0;
				boolean doorBy = false;
				for (int d = 0; d < 4; d++) {
					int nx = x + DX[d], nz = z + DZ[d];
					if (walled(nx, nz)) {
						walls++;
						if (wall < 0 || outer(nx, nz) && walls == 1)
							wall = d;
					}
					doorBy |= in(nx, nz) && door[at(nx, nz)];
				}
				if (wall < 0 || doorBy)
					continue;
				double worth = walls + tie(x, z, what.ordinal()) * 4;
				if (nearHall)
					for (int d = 0; d < 4; d++)
						worth += in(x + DX[d], z + DZ[d]) && kind[at(x + DX[d], z + DZ[d])] == HALL ? 1 : 0;
				spots.add(new double[] { worth, x, z, opposite(wall) });
			}
		spots.sort((a, b) -> Double.compare(b[0], a[0]));
		int run = runs++;
		for (double[] s : spots) {
			if (count <= 0)
				return;
			int size = items.size();
			put(what, (int) s[1], (int) s[2], (int) s[3], run);
			if (sound())
				count--;
			else
				undo(size);
		}
	}

	/** Every third or fourth cell of the open floor each way, over floor or desks alike. */
	void light() {
		for (int x = 2; x < 16; x += 4)
			for (int z = 2; z < 16; z += 4)
				if (kind[at(x, z)] == OPEN || kind[at(x, z)] == HALL)
					lights.add(at(x, z));
	}
}
