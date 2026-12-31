package me.daddychurchill.CityWorld.Support;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * One chunk of one floor of flats, planned before anything is drawn (8.2): a hall from the stairs, flats that each
 * have ONE front door onto the hall, rooms inside a flat joined only to each other, and a part for every room.
 *
 * <p>Players, 2026-12-27: "full of residential rooms that just led into each other ... The people living in one of
 * those rooms deep inside the building would've had to walk through other people's living rooms just to get
 * outside". The grid a building's floors are otherwise laid on (walls at 4 and 11, a door rolled for each) has no
 * idea of a flat. This has: {@link #check()} is that complaint as a number that must be zero.
 *
 * <p><b>How a building's chunks agree without a plan of the whole building.</b> The hall runs through the middle of
 * each chunk (cells 7 and 8): an arm west and east to every neighbour of the building there, and an arm north or
 * south only at the WEST end of each stretch two rows of chunks share (the caller's rule, from the 3x3 round a
 * chunk: north, and not both west and north-west), so every row is joined to the next exactly once. The stairs'
 * claim is part of the hall. Each chunk walls its own west and north edge toward a neighbour, so a flat never
 * crosses a chunk and each chunk can draw alone.
 *
 * <p><b>A studio floor</b> ({@link Shape#studio}: a building of one chunk, or a storey too narrow for a hall with
 * flats off it) is one open room with no walls in it but the stairwell's, a lobby at the stairs' mouth with the
 * front door in its side, and a bathroom beside the lobby where there is room (the owner's sketch, 2026-12-27).
 * Its floor is furnished in {@link Room#zones}: a place to sit, to cook, to sleep, with nothing between them.
 * Chunks of one building on such a storey stand open to each other: one loft.
 *
 * <p><b>A lobby floor</b> ({@link Shape#lobbyFloor}, the ground floor of a block of flats) is the same open floor
 * with nothing walled in but the flights: the stairs stand in it, a way is kept from each street door
 * ({@link Shape#entrances}) to the stairs' mouth, and its zones are a lobby's: a reception desk facing a street
 * door ({@link #deskDoor}), the letter boxes, and places to sit and wait. No one's home.
 *
 * <p><b>A block of one storey</b> has no floor over its lobby to live on (the owner, 2026-12-28: "all lobby no
 * apartment"): its ground floor is flats, and the hall is what lies inside the street doors ({@link Shape#entrances}
 * without {@code lobbyFloor}). A chunk that stands alone has a porch inside each door and a front door off each porch
 * ({@link #porches}); else, or where stairs come up from a basement, or a porch leads to no one's door, the hall runs
 * in from the street to the middle.
 *
 * <p><b>A home on the ground</b> ({@link #home}: a studio with street doors, the one storey of a block of one chunk
 * that has stairs down to a basement or up to a roof) is one open floor behind its own street doors, the flights standing
 * in it as in a lobby, a small bathroom in a corner. A hall round the stairs left such a floor nothing but strips.
 *
 * <p><b>A storage floor</b> ({@link #storage(Shape)}) is what a floor too small even for a studio is for (the owner,
 * 2026-12-28: "put storage areas in - crates etc so it has a purpose"): one STORE round the stairwell, open to the
 * stairs' mouth, with a way kept all round the stairwell and the cells along the outer walls left to be filled.
 *
 * <p><b>A floor of one large home</b> ({@link Shape#grand}) is {@link GrandPlan}'s: a landing at the stairs' mouth, one
 * front door, a great room and the rest off it.
 *
 * <p>No Minecraft class is used here: the plan is a pure function of its {@link Shape}, and can be tried by the
 * thousand outside the game.
 */
public final class FlatPlan {

	public static final byte OUT = 0, WALL = 1, HALL = 2, ROOM = 3;

	/** What a room is for. A flat of one room is a STUDIO; otherwise the room its front door opens on is LIVING. */
	public enum Role {
		STUDIO, LIVING, KITCHEN, BEDROOM, BATHROOM, DINING,
		/** A lobby floor's parts: the desk by a street door, the letter boxes, a place to sit and wait. */
		RECEPTION, MAIL, LOUNGE,
		/** A place too narrow to live in (what is left beside a stairwell): a store room off the hall. */
		STORE,
		/** A large home's other rooms ({@link GrandPlan}): a desk and books, a walk-in wardrobe, the hall inside its door. */
		STUDY, WARDROBE, FOYER
	}

	/**
	 * What is to be planned. {@code x1..x2}, {@code z1..z2}: the cells inside the outer walls, inclusive (0 or 15
	 * toward a neighbour of the same building). {@code arm*}: the hall runs to that edge. {@code wall*}: this chunk
	 * draws the party wall on that edge. {@code lobby}: the stairs' claim (their cells and the ring round them);
	 * {@code core}: the cells of the flights themselves, which no door may open on. {@code flatCells}: the size
	 * above which a flat is cut in two; {@code roomCells}: about the floor one room has; {@code bathCells}: the
	 * floor from which a flat has a bathroom; {@code outer}: the cells of the rectangle that are none of this floor
	 * ({@link #innerCorners}), or null.
	 */
	public record Shape(int x1, int x2, int z1, int z2, boolean armN, boolean armS, boolean armW, boolean armE,
			boolean wallN, boolean wallS, boolean wallW, boolean wallE, boolean[] outer, boolean[] lobby,
			boolean[] core, long seed,
			int flatCells, int roomCells, int bathCells, Stairs stairs, boolean studio, boolean lobbyFloor,
			int[] entrances, boolean grand) {
		public Shape(int x1, int x2, int z1, int z2, boolean armN, boolean armS, boolean armW, boolean armE,
				boolean wallN, boolean wallS, boolean wallW, boolean wallE, boolean[] outer, boolean[] lobby,
				boolean[] core, long seed, int flatCells, int roomCells, int bathCells, Stairs stairs, boolean studio,
				boolean lobbyFloor, int[] entrances) {
			this(x1, x2, z1, z2, armN, armS, armW, armE, wallN, wallS, wallW, wallE, outer, lobby, core, seed, flatCells,
					roomCells, bathCells, stairs, studio, lobbyFloor, entrances, false);
		}
	}

	/**
	 * Where a building set in from its chunks' edges turns an inner corner (it goes on past two sides of this chunk
	 * and not across the corner between them): the outside wall there, and the street behind it. Those cells lie in
	 * the floor's rectangle and are none of it: a bathroom one block wide came out a block short (2026-12-28).
	 */
	public static boolean[] innerCorners(int insetWE, int insetNS, boolean n, boolean s, boolean w, boolean e,
			boolean nw, boolean ne, boolean sw, boolean se) {
		boolean[] outer = new boolean[256];
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				boolean west = x <= insetWE, east = x >= 15 - insetWE, north = z <= insetNS, south = z >= 15 - insetNS;
				outer[at(x, z)] = n && w && !nw && north && west || n && e && !ne && north && east
						|| s && w && !sw && south && west || s && e && !se && south && east;
			}
		return outer;
	}

	/**
	 * A studio floor's stairwell, of the kind entered and left at one end: the corner of its four by four cells
	 * with the least x and z, and the side its mouth is on (0 north, 1 south, 2 west, 3 east).
	 */
	public record Stairs(int x, int z, int mouth) {
	}

	public static final class Room {
		public int unit;
		public Role role;
		/** The largest rectangle of the room's own cells, inclusive: what is furnished as the room. */
		public int x1, z1, x2, z2;
		public int cells;
		/** The room its way out is through; -1 for the room with the flat's front door. */
		public int parent = -1;
		/** How many rooms open off it. */
		public int children;
		/** A studio's floor as it is furnished: rectangles with a part each and nothing between them; else null. */
		public List<Room> zones;
	}

	/**
	 * A doorway, in the wall cell {@code x,z}. {@code alongZ}: the wall runs north-south there (the way through
	 * is east-west). {@code front}: a flat's front door, from the hall into {@code room}; else from {@code from}.
	 */
	public record Door(int x, int z, boolean alongZ, boolean front, int room, int from) {
	}

	public final byte[] kind = new byte[256];
	/** The room a ROOM cell belongs to. */
	public final int[] roomAt = new int[256];
	public final List<Room> rooms = new ArrayList<>();
	public final List<Door> doors = new ArrayList<>();
	public int units;
	/** The way through each flat, from its front door to every door in it: kept clear of furniture. */
	public final boolean[] way = new boolean[256];
	/** Floor given up: cells of a place with no way in from the hall, built solid. */
	public int solid;
	/** A studio floor (see the class comment). */
	public boolean studio;
	/** The ground floor of a block: an open lobby. */
	public boolean lobbyFloor;
	/** A storage floor: a floor too small to live on (see the class comment). */
	public boolean storage;
	/** A home on the ground: the one storey of a block of one chunk with stairs in it (see the class comment). */
	public boolean home;
	/** A storage floor's lights, a cell on each side of the stairwell, and a landing's: x * 16 + z. */
	public final List<Integer> lamps = new ArrayList<>();
	/** A cell of a studio's lobby, x * 16 + z, for its light; -1 when there is none. */
	public int lobbyAt = -1;
	/** A lobby floor: which street door its reception desk faces (0 north, 1 south, 2 west, 3 east); -1, none. */
	public int deskDoor = -1;

	/** A lobby floor: the cell inside each street door (north, south, west, east; x * 16 + z, -1 for none), or null. */
	public int[] entrances() {
		return shape.entrances;
	}

	private static final int MIN_UNIT = 9, MIN_ROOM = 6, MAX_ROOMS = 5;
	final boolean[] keep = new boolean[256]; // the cell each side of a door: never cut
	final boolean[] flight = new boolean[256]; // a studio or lobby floor's flights themselves
	final int[] unitAt = new int[256];
	final Shape shape;

	FlatPlan(Shape shape) {
		this.shape = shape;
	}

	static int at(int x, int z) {
		return x * 16 + z;
	}

	static boolean in(int x, int z) {
		return x >= 0 && x < 16 && z >= 0 && z < 16;
	}

	byte kindAt(int x, int z) {
		return in(x, z) ? kind[at(x, z)] : OUT;
	}

	boolean inside(int x, int z) {
		return x >= shape.x1 && x <= shape.x2 && z >= shape.z1 && z <= shape.z2
				&& (shape.outer == null || !shape.outer[at(x, z)]);
	}

	/** The plan, or null where the chunk has no neighbour of its building to run a hall to. */
	public static FlatPlan of(Shape shape) {
		if (shape.x2 - shape.x1 < 5 || shape.z2 - shape.z1 < 5)
			return null;
		if (shape.grand)
			return GrandPlan.of(shape);
		FlatPlan plan = new FlatPlan(shape);
		plan.studio = shape.studio;
		plan.lobbyFloor = shape.lobbyFloor;
		plan.home = shape.studio && !shape.lobbyFloor && shape.entrances != null;
		if (shape.studio)
			return plan.buildStudio() ? plan : null;
		if (plan.streetDoors() && !plan.stairs() && !(shape.armN || shape.armS || shape.armW || shape.armE)) {
			plan.porches = true;
			if (plan.build() && plan.porchesServe())
				return plan;
			plan = new FlatPlan(shape);
		}
		return plan.build() ? plan : null;
	}

	/** Whether the floor has a street door of its own. */
	private boolean streetDoors() {
		if (shape.entrances != null)
			for (int e : shape.entrances)
				if (e >= 0)
					return true;
		return false;
	}

	/** Whether stairs come up to this floor or leave it: they are to be got to from the street. */
	private boolean stairs() {
		if (shape.lobby != null)
			for (int x = shape.x1; x <= shape.x2; x++)
				for (int z = shape.z1; z <= shape.z2; z++)
					if (shape.lobby[at(x, z)])
						return true;
		return false;
	}

	/** Whether each street door has a porch of its own inside it, not a hall that runs on into the building. */
	private boolean porches;

	/** Whether every porch has someone's front door in its walls: one without is a cupboard with a street door. */
	private boolean porchesServe() {
		for (int side = 0; side < 4; side++) {
			int e = shape.entrances[side];
			if (e < 0)
				continue;
			boolean served = false;
			for (Door d : doors)
				if (d.front) {
					int a = at(d.alongZ ? d.x - 1 : d.x, d.alongZ ? d.z : d.z - 1), b = at(d.alongZ ? d.x + 1 : d.x, d.alongZ ? d.z : d.z + 1);
					served |= inPorch(side, a) || inPorch(side, b);
				}
			if (!served)
				return false;
		}
		return true;
	}

	/** Whether a cell is of the porch inside that street door: three cells along the wall, two in from it. */
	private boolean inPorch(int side, int c) {
		int e = shape.entrances[side], dx = c / 16 - e / 16, dz = c % 16 - e % 16;
		int in = side == 0 ? dz : side == 1 ? -dz : side == 2 ? dx : -dx, along = side < 2 ? dx : dz;
		return e >= 0 && in >= 0 && in <= 1 && Math.abs(along) <= 1;
	}

	// ---- a landing --------------------------------------------------------------------------------------

	/** A floor that is only the way from its stairs to the home in the chunk beside it. */
	public boolean landing;

	/**
	 * The strip round the stairs of a tapered block, too narrow for a home of its own, where the building goes on in
	 * the chunk beside it: all of it walked. (Such a floor fell back on the old grid of cells, whose walls stood across
	 * the way: two homes in 45 of one tower could not be got to, 2026-12-30.) Null where the stairs do not fit.
	 */
	public static FlatPlan landing(Shape shape) {
		FlatPlan plan = new FlatPlan(shape);
		plan.studio = plan.landing = true;
		return plan.buildLanding() ? plan : null;
	}

	private boolean buildLanding() {
		java.util.Arrays.fill(roomAt, -1);
		java.util.Arrays.fill(unitAt, -1);
		Shape s = shape;
		if (s.stairs == null)
			return false;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				if (inside(x, z))
					kind[at(x, z)] = ROOM;
		partyWalls();
		for (int a = 0; a <= 3; a++)
			for (int b = -4; b <= -1; b++) {
				int c = cell(a, b);
				boolean ring = a == 0 || a == 3 || b == -4;
				if (ring && c >= 0 && s.outer != null && s.outer[c])
					continue;
				if (c < 0 || !inside(c / 16, c % 16))
					return false;
				kind[c] = ring ? WALL : HALL;
				flight[c] = kind[c] == HALL;
			}
		if (!isRoom(cell(1, 0)) && !isRoom(cell(2, 0)))
			return false;
		lobbyAt = isRoom(cell(1, 0)) ? cell(1, 0) : cell(2, 0);
		List<Integer> walked = flood(lobbyAt / 16, lobbyAt % 16, new boolean[256]);
		for (int c = 0; c < 256; c++)
			if (kind[c] == ROOM)
				kind[c] = walked.contains(c) ? HALL : WALL;
		lamps.add(lobbyAt);
		for (int c : walked)
			if (c / 16 % 5 == 2 && c % 16 % 5 == 2)
				lamps.add(c);
		return true;
	}

	// ---- a storage floor --------------------------------------------------------------------------------

	/** The storage plan of a floor (its {@code studio} shape), or null where there is no way round the stairs. */
	public static FlatPlan storage(Shape shape) {
		FlatPlan plan = new FlatPlan(shape);
		plan.storage = true;
		return plan.buildStorage() ? plan : null;
	}

	private boolean buildStorage() {
		java.util.Arrays.fill(roomAt, -1);
		java.util.Arrays.fill(unitAt, -1);
		Shape s = shape;
		if (s.x2 - s.x1 < 2 || s.z2 - s.z1 < 2)
			return false;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				if (inside(x, z))
					kind[at(x, z)] = ROOM;
		partyWalls();
		int start = -1;
		if (s.stairs != null) {
			for (int a = 0; a <= 3; a++)
				for (int b = -4; b <= -1; b++) {
					int c = cell(a, b);
					if (c < 0 || !inside(c / 16, c % 16))
						return false;
					kind[c] = a == 0 || a == 3 || b == -4 ? WALL : HALL;
					flight[c] = kind[c] == HALL;
				}
			if (!isRoom(cell(1, 0)) || !isRoom(cell(2, 0)))
				return false;
			kind[cell(1, 0)] = kind[cell(2, 0)] = HALL;
			start = lobbyAt = cell(1, 0);
			// the way round the stairwell: every cell that touches it. Behind the stairs, where that is all the
			// floor there is, only the corners: a cupboard there costs nobody a way through
			boolean narrow = !isRoom(cell(0, -6)) && !isRoom(cell(3, -6));
			for (int a = -1; a <= 4; a++)
				for (int b = -5; b <= 0; b++) {
					int c = cell(a, b);
					if (isRoom(c) && !(narrow && b == -5 && a >= 0 && a <= 3))
						way[c] = true;
				}
			for (int c : new int[] { cell(1, 0), cell(-1, -2), cell(4, -2), cell(1, -5) })
				if (c >= 0 && (kind[c] == HALL || way[c]))
					lamps.add(c);
		} else {
			// no stairs come here: the middle of the floor is walked, its edge filled
			for (int x = s.x1 + 1; x < s.x2; x++)
				for (int z = s.z1 + 1; z < s.z2; z++)
					way[at(x, z)] = kind[at(x, z)] == ROOM;
			start = at((s.x1 + s.x2) / 2, (s.z1 + s.z2) / 2);
			if (kind[start] != ROOM)
				return false;
			lamps.add(start);
		}
		// what cannot be walked to from the stairs is built solid
		boolean[] seen = new boolean[256];
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(start);
		seen[start] = true;
		List<Integer> cells = new ArrayList<>();
		while (!queue.isEmpty()) {
			int c = queue.poll();
			if (kind[c] == ROOM)
				cells.add(c);
			for (int[] w : WAYS) {
				int nx = c / 16 + w[0], nz = c % 16 + w[1];
				if (in(nx, nz) && !seen[at(nx, nz)] && (kind[at(nx, nz)] == ROOM
						|| kind[at(nx, nz)] == HALL && !flight[at(nx, nz)])) {
					seen[at(nx, nz)] = true;
					queue.add(at(nx, nz));
				}
			}
		}
		if (cells.isEmpty())
			return false;
		for (int c = 0; c < 256; c++)
			if (kind[c] == ROOM && !seen[c]) {
				kind[c] = WALL;
				way[c] = false;
				solid++;
			}
		units = 1;
		Room store = new Room();
		store.role = Role.STORE;
		store.cells = cells.size();
		store.x1 = s.x1;
		store.z1 = s.z1;
		store.x2 = s.x2;
		store.z2 = s.z2;
		rooms.add(store);
		for (int c : cells) {
			roomAt[c] = 0;
			unitAt[c] = 0;
		}
		return true;
	}

	/** What is wrong with a storage floor: a cell of it, or of its way, that the stairs' mouth does not lead to. */
	private List<String> checkStorage() {
		List<String> wrong = new ArrayList<>();
		if (shape.stairs != null && (kindAt(cell(1, 0) / 16, cell(1, 0) % 16) != HALL || lobbyAt != cell(1, 0)))
			wrong.add("a storage floor with nothing kept at the stairs' mouth");
		// the way alone, as if everything beside it were filled to the ceiling
		for (boolean onWay : new boolean[] { true, false }) {
			int start = shape.stairs != null ? lobbyAt : at((shape.x1 + shape.x2) / 2, (shape.z1 + shape.z2) / 2);
			boolean[] seen = new boolean[256];
			ArrayDeque<Integer> queue = new ArrayDeque<>();
			queue.add(start);
			seen[start] = true;
			while (!queue.isEmpty()) {
				int c = queue.poll();
				for (int[] w : WAYS) {
					int nx = c / 16 + w[0], nz = c % 16 + w[1];
					if (!in(nx, nz) || seen[at(nx, nz)] || flight[at(nx, nz)])
						continue;
					int n = at(nx, nz);
					if (kind[n] == HALL || kind[n] == ROOM && (way[n] || !onWay)) {
						seen[n] = true;
						queue.add(n);
					}
				}
			}
			for (int c = 0; c < 256; c++)
				if (kind[c] == ROOM && !seen[c] && (way[c] || !onWay))
					wrong.add((onWay ? "the way round a storage floor is broken at " : "a storage floor's cell is shut off at ")
							+ c / 16 + "," + c % 16);
		}
		// and nothing but the mouth opens on the flights
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++)
				if (kind[at(x, z)] == ROOM)
					for (int[] w : WAYS)
						if (in(x + w[0], z + w[1]) && flight[at(x + w[0], z + w[1])])
							wrong.add("a storage floor lies open to the flights at " + x + "," + z);
		return wrong;
	}

	// ---- a studio floor ---------------------------------------------------------------------------------

	/**
	 * A cell by where it lies from the stairs' mouth: {@code a} across the stairwell (0 and 3 are its side walls),
	 * {@code b} out from the mouth (0 is the first cell in front of it, -1 to -4 the stairwell itself). -1 when
	 * that is off the chunk.
	 */
	int cell(int a, int b) {
		Stairs t = shape.stairs;
		int x, z;
		switch (t.mouth) {
		case 0 -> {
			x = t.x + a;
			z = t.z - 1 - b;
		}
		case 1 -> {
			x = t.x + a;
			z = t.z + 4 + b;
		}
		case 2 -> {
			x = t.x - 1 - b;
			z = t.z + a;
		}
		default -> {
			x = t.x + 4 + b;
			z = t.z + a;
		}
		}
		return in(x, z) ? at(x, z) : -1;
	}

	boolean isRoom(int c) {
		return c >= 0 && kind[c] == ROOM;
	}

	private void setWall(int c) {
		if (c >= 0 && kind[c] == ROOM)
			kind[c] = WALL;
	}

	/** The {@code k}th cell out from the stairwell's side wall, on the low side (-1) or the high side. */
	private static int beside(int side, int k) {
		return side < 0 ? -k : 3 + k;
	}

	private boolean buildStudio() {
		java.util.Arrays.fill(roomAt, -1);
		java.util.Arrays.fill(unitAt, -1);
		Shape s = shape;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				if (inside(x, z))
					kind[at(x, z)] = ROOM;
		partyWalls();

		int frontWall = -1, frontIn = -1;
		boolean frontAlongZ = false;
		int[] bathDoor = null; // {wall cell, the studio's cell, the bathroom's cell}
		boolean[] bath = new boolean[256];
		List<Integer> bathCells = new ArrayList<>(), mouthCells = new ArrayList<>();
		if (s.stairs != null) {
			boolean ns = s.stairs.mouth < 2; // the flights run north-south, and so do the walls beside them
			for (int a = 0; a <= 3; a++)
				for (int b = -4; b <= -1; b++) {
					int c = cell(a, b);
					boolean ring = a == 0 || a == 3 || b == -4;
					// where the building turns an inner corner by the stairs, its outside wall is their wall
					if (ring && c >= 0 && s.outer != null && s.outer[c])
						continue;
					if (c < 0 || !inside(c / 16, c % 16))
						return false;
					kind[c] = ring ? WALL : HALL;
					flight[c] = kind[c] == HALL;
				}
			if (s.lobbyFloor || home) {
				// a lobby floor or a home on the ground: the flights stand open in it, the two cells in front of their
				// mouth kept as hall
				for (int b = 0; b <= 1; b++)
					for (int a = 1; a <= 2; a++)
						if (isRoom(cell(a, b))) {
							kind[cell(a, b)] = HALL;
							if (lobbyAt < 0)
								lobbyAt = cell(a, b);
						}
				for (int a = 1; a <= 2; a++)
					if (isRoom(cell(a, 2)))
						mouthCells.add(cell(a, 2));
			} else {
			// the lobby: the floor in front of the mouth, to the outer wall where that is near, else two cells
			int space = 0;
			while (isRoom(cell(0, space)) && isRoom(cell(1, space)) && isRoom(cell(2, space)) && isRoom(cell(3, space)))
				space++;
			boolean closed = cell(1, space) >= 0; // a wall beyond, not the edge of the chunk
			boolean part = false; // beyond it an inner corner of the building on one side, floor on the other
			for (int a = 0; a <= 3; a++)
				part |= isRoom(cell(a, space));
			int deep = part ? Math.min(space, 2) : closed && space <= 4 ? space : space >= 3 ? 2 : space == 2 ? 1 : 0;
			if (deep < 1)
				return false;
			boolean end = part || deep < space;
			for (int b = 0; b < deep; b++) {
				kind[cell(1, b)] = kind[cell(2, b)] = HALL;
				kind[cell(0, b)] = kind[cell(3, b)] = WALL;
			}
			if (end)
				for (int a = 0; a <= 3; a++)
					if (isRoom(cell(a, deep)))
						kind[cell(a, deep)] = WALL;
			lobbyAt = cell(1, Math.min(1, deep - 1));

			// the front door in one side of the lobby, the bathroom on the other
			int[] room = new int[2];
			for (int i = 0; i < 2; i++)
				for (boolean on = true; on; room[i] += on ? 1 : 0)
					for (int b = 0; b < deep; b++)
						on &= isRoom(cell(beside(i == 0 ? -1 : 1, room[i] + 1), b));
			int doorB = Math.min(1, deep - 1), side;
			if (room[0] >= 2 && room[1] >= 2)
				side = (mix(s.seed) & 1) == 0 ? -1 : 1;
			else
				side = room[0] >= 2 ? -1 : room[1] >= 2 ? 1 : room[0] >= 1 ? -1 : room[1] >= 1 ? 1 : 0;
			if (side != 0) {
				frontWall = cell(side < 0 ? 0 : 3, doorB);
				frontIn = cell(beside(side, 1), doorB);
				frontAlongZ = ns;
			} else if (end && isRoom(cell(1, deep + 1))) {
				frontWall = cell(1, deep);
				frontIn = cell(1, deep + 1);
				frontAlongZ = !ns;
			} else
				return false;

			if (side != 0 && deep >= 2) {
				int bs = -side, av = room[bs < 0 ? 0 : 1];
				boolean shut = cell(beside(bs, av + 1), 0) >= 0;
				// to the outer wall where that is near; else three cells and a wall, never leaving a strip of one
				int wide = shut && av <= 4 ? av : av >= 6 || !shut && av >= 4 ? 3 : av == 5 || av == 3 ? 2 : 0;
				// its door where the most can stand inside (of a room two cells wide, one side lets one piece stand)
				int k = 0;
				if (wide >= 2) {
					int a = cell(beside(bs, 1), 0), b = cell(beside(bs, wide), deep - 1);
					Bath room2 = new Bath(Math.min(a / 16, b / 16), Math.min(a % 16, b % 16), Math.max(a / 16, b / 16),
							Math.max(a % 16, b % 16), List.of(), -1, -1, -1, false, 0);
					for (int i : new int[] { 1 + (wide - 1) / 2, 1, 2, 3, 4 })
						if (i <= wide && isRoom(cell(beside(bs, i), -2)) && (k == 0 || standing(room2,
								cell(beside(bs, i), 0)) > standing(room2, cell(beside(bs, k), 0))))
							k = i;
				}
				if (k > 0) {
					boolean sideWall = wide < av;
					for (int i = 1; i <= wide + (sideWall ? 1 : 0); i++) {
						setWall(cell(beside(bs, i), -1));
						if (end)
							setWall(cell(beside(bs, i), deep));
					}
					if (sideWall)
						for (int b = 0; b < deep; b++)
							setWall(cell(beside(bs, wide + 1), b));
					for (int i = 1; i <= wide; i++)
						for (int b = 0; b < deep; b++) {
							int c = cell(beside(bs, i), b);
							bath[c] = true;
							bathCells.add(c);
						}
					bathDoor = new int[] { cell(beside(bs, k), -1), cell(beside(bs, k), -2), cell(beside(bs, k), 0) };
				}
			}
			}
		}

		// the studio: every cell that can be walked to from its front door (from anywhere, where the floor has no
		// stairs of its own and is entered from the chunk beside it)
		int start = frontIn;
		if (home) // its street doors are its front doors
			for (int c : s.entrances)
				if (start < 0 && isRoom(c))
					start = frontIn = c;
		for (int c = 0; c < 256 && start < 0; c++)
			if (kind[c] == ROOM && !bath[c])
				start = c;
		if (start < 0)
			return false;
		boolean[] seen = new boolean[256];
		for (int c = 0; c < 256; c++)
			seen[c] = bath[c];
		List<Integer> cells = flood(start / 16, start % 16, seen);
		if (bathDoor != null && !cells.contains(bathDoor[1]))
			return false;
		for (int c = 0; c < 256; c++)
			if (kind[c] == ROOM && !seen[c]) {
				kind[c] = WALL;
				solid++;
			}
		boolean bathAlongZ = s.stairs != null && s.stairs.mouth >= 2;
		if (home && cells.size() >= s.bathCells) {
			// a small bathroom in a corner of it, as a flat of one room has
			List<Bath> places = baths(cells);
			if (!places.isEmpty()) {
				Bath place = places.get(0);
				set(place, true);
				for (int c : cells)
					if (place.has(c)) {
						bath[c] = true;
						bathCells.add(c);
					}
				cells = place.rest(cells);
				bathDoor = new int[] { place.wall, place.out, place.in };
				bathAlongZ = place.alongZ;
			}
		}
		int[] rect = largestRect(cells);
		if (rect[2] - rect[0] < 2 || rect[3] - rect[1] < 2)
			return false;

		units = 1;
		Room studio = new Room();
		studio.role = Role.STUDIO;
		studio.cells = cells.size();
		studio.x1 = rect[0];
		studio.z1 = rect[1];
		studio.x2 = rect[2];
		studio.z2 = rect[3];
		rooms.add(studio);
		for (int c : cells) {
			roomAt[c] = 0;
			unitAt[c] = 0;
		}
		if (frontWall >= 0)
			doors.add(new Door(frontWall / 16, frontWall % 16, frontAlongZ, true, 0, -1));
		List<Integer> all = new ArrayList<>(cells);
		if (bathDoor != null) {
			Room room = new Room();
			room.role = Role.BATHROOM;
			room.parent = 0;
			room.cells = bathCells.size();
			int[] r = largestRect(bathCells);
			room.x1 = r[0];
			room.z1 = r[1];
			room.x2 = r[2];
			room.z2 = r[3];
			rooms.add(room);
			studio.children++;
			for (int c : bathCells) {
				roomAt[c] = 1;
				unitAt[c] = 0;
			}
			// (a studio's bathroom door is in the wall that runs across the stairs' line)
			doors.add(new Door(bathDoor[0] / 16, bathDoor[0] % 16, bathAlongZ, false, 1, 0));
			all.addAll(bathCells);
		}
		zones(studio, cells, frontIn);
		// a lobby floor's ways: from each street door to the mouth of the stairs
		if (s.entrances != null)
			for (int c : s.entrances)
				if (c >= 0 && c < 256 && kind[c] == ROOM)
					mouthCells.add(c);
		ways(all, frontWall, start, 0, mouthCells);
		return true;
	}

	// how far a street door's cell is from a zone's rectangle (0: inside it); a door this floor has not: a long way
	private int doorGap(Room zone, int side) {
		int[] doors = shape.entrances;
		if (doors == null || side >= doors.length || doors[side] < 0 || doors[side] >= 256 || kind[doors[side]] != ROOM)
			return Integer.MAX_VALUE;
		int x = doors[side] / 16, z = doors[side] % 16;
		return Math.max(0, Math.max(zone.x1 - x, x - zone.x2)) + Math.max(0, Math.max(zone.z1 - z, z - zone.z2));
	}

	/** The street door nearest a zone (0 north, 1 south, 2 west, 3 east), or -1. */
	private int doorNearest(Room zone) {
		int best = -1, gap = Integer.MAX_VALUE;
		for (int side = 0; side < 4; side++)
			if (doorGap(zone, side) < gap) {
				gap = doorGap(zone, side);
				best = side;
			}
		return best;
	}

	/** The zone nearest any street door (the first of equals: the largest), leaving out {@code not}; -1, no door. */
	private int nearestToDoor(List<Room> zones, int not) {
		int best = -1, gap = Integer.MAX_VALUE;
		for (int i = 0; i < zones.size(); i++) {
			int side = i == not ? -1 : doorNearest(zones.get(i));
			if (side >= 0 && doorGap(zones.get(i), side) < gap) {
				gap = doorGap(zones.get(i), side);
				best = i;
			}
		}
		return best;
	}

	/** A studio's floor in rectangles, the largest first, each halved while it is longer than nine; and their parts. */
	private void zones(Room studio, List<Integer> cells, int doorCell) {
		studio.zones = new ArrayList<>();
		List<Integer> rest = new ArrayList<>(cells);
		while (!rest.isEmpty() && studio.zones.size() < 8) {
			int[] r = largestRect(rest);
			if (r[2] - r[0] < 2 || r[3] - r[1] < 2)
				break;
			halve(r, studio.zones);
			rest.removeIf(c -> c / 16 >= r[0] && c / 16 <= r[2] && c % 16 >= r[1] && c % 16 <= r[3]);
		}
		List<Room> zones = studio.zones;
		if (shape.lobbyFloor) {
			// nobody's home: places to sit and wait, and by a street door the desk and the letter boxes, each in the
			// part of the floor nearest a door (the desk facing that door)
			zones.sort((a, b) -> b.cells - a.cells);
			for (Room zone : zones)
				zone.role = Role.LOUNGE;
			int desk = nearestToDoor(zones, -1);
			if (desk >= 0) {
				zones.get(desk).role = Role.RECEPTION;
				deskDoor = doorNearest(zones.get(desk));
				int mail = nearestToDoor(zones, desk);
				if (mail >= 0)
					zones.get(mail).role = Role.MAIL;
			}
			return;
		}
		if (zones.size() == 1) {
			zones.get(0).role = Role.STUDIO;
			return;
		}
		// the zone the front door opens on (the nearest, where it opens on none) is where one sits
		Room home = null;
		if (doorCell >= 0) {
			int best = 99;
			for (Room zone : zones) {
				int dx = Math.max(0, Math.max(zone.x1 - doorCell / 16, doorCell / 16 - zone.x2));
				int dz = Math.max(0, Math.max(zone.z1 - doorCell % 16, doorCell % 16 - zone.z2));
				if (dx + dz < best) {
					best = dx + dz;
					home = zone;
				}
			}
			home.role = Role.LIVING;
		}
		List<Room> others = new ArrayList<>(zones);
		others.remove(home);
		others.sort((a, b) -> b.cells - a.cells);
		// with a front door: a bed in the biggest of the rest, then a kitchen. A floor entered from the chunk
		// beside it is more of that chunk's flat: no second kitchen.
		Role[] order = home != null
				? new Role[] { Role.BEDROOM, Role.KITCHEN, Role.DINING, Role.LIVING, Role.BEDROOM, Role.DINING }
				: new Role[] { Role.LIVING, Role.BEDROOM, Role.DINING, Role.BEDROOM, Role.LIVING, Role.DINING };
		for (int i = 0; i < others.size(); i++)
			others.get(i).role = order[i % order.length];
	}

	static void halve(int[] r, List<Room> out) {
		int w = r[2] - r[0] + 1, d = r[3] - r[1] + 1;
		if (Math.max(w, d) > 9) {
			if (w >= d) {
				int mid = r[0] + w / 2 - 1;
				halve(new int[] { r[0], r[1], mid, r[3] }, out);
				halve(new int[] { mid + 1, r[1], r[2], r[3] }, out);
			} else {
				int mid = r[1] + d / 2 - 1;
				halve(new int[] { r[0], r[1], r[2], mid }, out);
				halve(new int[] { r[0], mid + 1, r[2], r[3] }, out);
			}
			return;
		}
		Room zone = new Room();
		zone.x1 = r[0];
		zone.z1 = r[1];
		zone.x2 = r[2];
		zone.z2 = r[3];
		zone.cells = w * d;
		out.add(zone);
	}

	// ---- a floor of flats off a hall ----------------------------------------------------------------------

	/** Party walls on the edges that are this chunk's to draw. */
	void partyWalls() {
		Shape s = shape;
		for (int x = s.x1; x <= s.x2; x++) {
			if (s.wallN)
				wall(x, s.z1);
			if (s.wallS)
				wall(x, s.z2);
		}
		for (int z = s.z1; z <= s.z2; z++) {
			if (s.wallW)
				wall(s.x1, z);
			if (s.wallE)
				wall(s.x2, z);
		}
	}

	private boolean build() {
		java.util.Arrays.fill(roomAt, -1);
		java.util.Arrays.fill(unitAt, -1);
		Shape s = shape;
		boolean arms = s.armN || s.armS || s.armW || s.armE || streetDoors() && !porches;
		boolean anyLobby = false;
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++) {
				if (!inside(x, z))
					continue;
				kind[at(x, z)] = ROOM;
				if (s.lobby != null && s.lobby[at(x, z)]) {
					kind[at(x, z)] = HALL;
					anyLobby = true;
				}
			}
		// a building of one chunk keeps the grid: round the stairs in its middle there is only a ring two cells wide
		if (!arms && !porches)
			return false;
		if (porches)
			for (int c = 0; c < 256; c++)
				for (int side = 0; side < 4; side++)
					if (kind[c] == ROOM && inPorch(side, c))
						kind[c] = HALL;

		// the hall: the middle, and an arm to each edge it is to reach
		if (arms) {
			boolean touches = false; // do the stairs' cells meet the arms already?
			for (int x = 7; x <= 8; x++)
				for (int z = 7; z <= 8; z++)
					touches |= hall(x, z);
			if (s.armW)
				for (int x = s.x1; x < 7; x++)
					touches |= hall(x, 7) | hall(x, 8);
			if (s.armE)
				for (int x = 9; x <= s.x2; x++)
					touches |= hall(x, 7) | hall(x, 8);
			if (s.armN)
				for (int z = s.z1; z < 7; z++)
					touches |= hall(7, z) | hall(8, z);
			if (s.armS)
				for (int z = 9; z <= s.z2; z++)
					touches |= hall(7, z) | hall(8, z);
			if (s.entrances != null) // from each street door straight in to the middle, two wide
				for (int side = 0; side < 4; side++) {
					int e = s.entrances[side];
					if (e < 0)
						continue;
					int x = e / 16, z = e % 16, toward = side % 2 == 0 ? 1 : -1; // (the doors stand one off the middle)
					for (; side < 2 ? z != 7 && z != 8 : x != 7 && x != 8; x += side < 2 ? 0 : toward, z += side < 2 ? toward : 0) {
						hall(x, z);
						hall(side < 2 ? x < 7 ? x + 1 : x - 1 : x, side < 2 ? z : z < 7 ? z + 1 : z - 1);
					}
				}
			if (anyLobby && !touches && !joined())
				joinLobby();
		}

		partyWalls();
		// and a wall round the hall, corners too
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				if (kind[at(x, z)] == ROOM)
					ring: for (int dx = -1; dx <= 1; dx++)
						for (int dz = -1; dz <= 1; dz++)
							if (kindAt(x + dx, z + dz) == HALL) {
								kind[at(x, z)] = WALL;
								break ring;
							}

		// a strip one cell wide is no room: it is built solid
		for (boolean again = true; again;) {
			again = false;
			for (int x = s.x1; x <= s.x2; x++)
				for (int z = s.z1; z <= s.z2; z++)
					if (kind[at(x, z)] == ROOM && (kindAt(x - 1, z) != ROOM && kindAt(x + 1, z) != ROOM
							|| kindAt(x, z - 1) != ROOM && kindAt(x, z + 1) != ROOM)) {
						kind[at(x, z)] = WALL;
						solid++;
						again = true;
					}
		}

		// what is left is flats: each piece of floor, cut in two while it is too big for one
		boolean[] seen = new boolean[256];
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++)
				if (kind[at(x, z)] == ROOM && !seen[at(x, z)]) {
					List<Integer> cells = flood(x, z, seen);
					if (cells.size() < MIN_UNIT || frontDoors(cells).isEmpty()) {
						for (int c : cells)
							kind[c] = WALL;
						solid += cells.size();
					} else
						cutFlats(cells);
				}
		if (!porches)
			landings();
		return true;
	}

	/**
	 * Floor given up beside the hall is a part of the hall: with the stairs in the middle of a building set in by two,
	 * the strips along its outer walls are one cell wide, and built solid they stood as brick behind the windows (the
	 * owner, 2026-12-29: "weird 1 chunk building - with bricks lining inside the windows"). A wall that parts nothing
	 * goes with it, and so does the hall's own wall where it stood right against the outside wall: every cell round a
	 * room stays, and so do the party walls.
	 */
	private void landings() {
		Shape s = shape;
		boolean[] open = new boolean[256], seen = new boolean[256];
		for (int x = s.x1; x <= s.x2; x++)
			for (int z = s.z1; z <= s.z2; z++) {
				if (kind[at(x, z)] != WALL || s.wallN && z == s.z1 || s.wallS && z == s.z2 || s.wallW && x == s.x1
						|| s.wallE && x == s.x2)
					continue;
				boolean parts = false;
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++)
						parts |= kindAt(x + dx, z + dz) == ROOM;
				open[at(x, z)] = !parts;
			}
		for (int first = 0; first < 256; first++) {
			if (!open[first] || seen[first])
				continue;
			List<Integer> piece = new ArrayList<>();
			ArrayDeque<Integer> queue = new ArrayDeque<>();
			queue.add(first);
			seen[first] = true;
			boolean reached = false;
			int given = 0;
			while (!queue.isEmpty()) {
				int c = queue.poll();
				piece.add(c);
				boolean byHall = false;
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++)
						byHall |= kindAt(c / 16 + dx, c % 16 + dz) == HALL;
				given += byHall ? 0 : 1; // (a cell off the hall is floor given up; one beside it was the hall's wall)
				for (int[] w : WAYS) {
					int nx = c / 16 + w[0], nz = c % 16 + w[1];
					reached |= kindAt(nx, nz) == HALL;
					if (in(nx, nz) && open[at(nx, nz)] && !seen[at(nx, nz)]) {
						seen[at(nx, nz)] = true;
						queue.add(at(nx, nz));
					}
				}
			}
			if (!reached)
				continue;
			for (int c : piece)
				kind[c] = HALL;
			solid = Math.max(0, solid - given);
			if (given > 0)
				lamps.add(piece.get(piece.size() / 2));
		}
	}

	/** Marks a cell hall; true if it was the stairs' already. */
	private boolean hall(int x, int z) {
		if (!inside(x, z))
			return false;
		boolean was = kind[at(x, z)] == HALL;
		kind[at(x, z)] = HALL;
		return was;
	}

	private void wall(int x, int z) {
		if (kind[at(x, z)] != HALL && inside(x, z))
			kind[at(x, z)] = WALL;
	}

	/** Whether every hall cell can be walked to from the first. */
	private boolean joined() {
		int first = -1, count = 0;
		for (int i = 0; i < 256; i++)
			if (kind[i] == HALL) {
				count++;
				if (first < 0)
					first = i;
			}
		if (first < 0)
			return true;
		boolean[] seen = new boolean[256];
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(first);
		seen[first] = true;
		int reached = 0;
		while (!queue.isEmpty()) {
			int c = queue.poll();
			reached++;
			int x = c / 16, z = c % 16;
			for (int[] d : WAYS)
				if (kindAt(x + d[0], z + d[1]) == HALL && !seen[at(x + d[0], z + d[1])]) {
					seen[at(x + d[0], z + d[1])] = true;
					queue.add(at(x + d[0], z + d[1]));
				}
		}
		return reached == count;
	}

	static final int[][] WAYS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

	/** A way two cells wide from the stairs' nearest cell to the middle of the chunk. */
	private void joinLobby() {
		int best = -1, bestD = 99;
		for (int x = shape.x1; x <= shape.x2; x++)
			for (int z = shape.z1; z <= shape.z2; z++)
				if (shape.lobby[at(x, z)]) {
					int d = Math.abs(x - 7) + Math.abs(z - 7);
					if (d < bestD) {
						bestD = d;
						best = at(x, z);
					}
				}
		int x = best / 16, z = best % 16;
		while (x != 7) {
			x += x < 7 ? 1 : -1;
			hall(x, z);
			hall(x, Math.min(shape.z2, z + 1));
		}
		while (z != 7) {
			z += z < 7 ? 1 : -1;
			hall(7, z);
			hall(8, z);
		}
	}

	private List<Integer> flood(int x0, int z0, boolean[] seen) {
		List<Integer> cells = new ArrayList<>();
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(at(x0, z0));
		seen[at(x0, z0)] = true;
		while (!queue.isEmpty()) {
			int c = queue.poll();
			cells.add(c);
			int x = c / 16, z = c % 16;
			for (int[] d : WAYS) {
				int nx = x + d[0], nz = z + d[1];
				if (kindAt(nx, nz) == ROOM && !seen[at(nx, nz)]) {
					seen[at(nx, nz)] = true;
					queue.add(at(nx, nz));
				}
			}
		}
		return cells;
	}

	/** The pieces a set of cells falls into (those of them that are still floor). */
	private List<List<Integer>> pieces(List<Integer> cells) {
		boolean[] seen = new boolean[256];
		java.util.Arrays.fill(seen, true);
		for (int c : cells)
			if (kind[c] == ROOM)
				seen[c] = false;
		List<List<Integer>> out = new ArrayList<>();
		for (int c : cells)
			if (!seen[c])
				out.add(flood(c / 16, c % 16, seen));
		return out;
	}

	/**
	 * Where a front door could be for these cells: a wall cell in a straight run of wall, the hall on one side of
	 * it (not a flight of stairs) and one of the cells on the other. Each is {wall cell, the cell inside, 1 if the
	 * wall runs north-south}.
	 */
	List<int[]> frontDoors(List<Integer> cells) {
		boolean[] mine = new boolean[256];
		for (int c : cells)
			mine[c] = kind[c] == ROOM;
		List<int[]> out = new ArrayList<>();
		for (int c : cells) {
			if (!mine[c])
				continue;
			int x = c / 16, z = c % 16;
			for (int[] d : WAYS) {
				int wx = x + d[0], wz = z + d[1], hx = wx + d[0], hz = wz + d[1];
				if (kindAt(wx, wz) != WALL || kindAt(hx, hz) != HALL || !inside(wx, wz))
					continue;
				if (shape.core != null && shape.core[at(hx, hz)])
					continue;
				// the wall goes on both ways from the doorway
				if (kindAt(wx + d[1], wz + d[0]) == ROOM || kindAt(wx - d[1], wz - d[0]) == ROOM
						|| kindAt(wx + d[1], wz + d[0]) == HALL || kindAt(wx - d[1], wz - d[0]) == HALL)
					continue;
				out.add(new int[] { at(wx, wz), c, d[0] != 0 ? 1 : 0 });
			}
		}
		return out;
	}

	private void cutFlats(List<Integer> cells) {
		if (cells.size() > shape.flatCells) {
			int[] box = box(cells);
			boolean xFirst = box[2] - box[0] >= box[3] - box[1];
			for (int pass = 0; pass < 2; pass++) {
				boolean alongZ = (pass == 0) == xFirst; // a wall running north-south cuts the x axis
				int lo = alongZ ? box[0] : box[1], hi = alongZ ? box[2] : box[3], mid = (lo + hi) / 2;
				for (int step = 0; step <= hi - lo; step++) {
					int line = mid + (step % 2 == 0 ? step / 2 : -(step + 1) / 2);
					if (line <= lo + 1 || line >= hi - 1)
						continue;
					List<Integer> cut = line(cells, alongZ, line);
					if (cut.isEmpty())
						continue;
					for (int c : cut)
						kind[c] = WALL;
					List<List<Integer>> parts = pieces(cells);
					boolean good = parts.size() >= 2;
					for (List<Integer> part : parts)
						good &= part.size() >= MIN_UNIT * 2 && roomy(part) && !frontDoors(part).isEmpty();
					if (good) {
						for (List<Integer> part : parts)
							cutFlats(part);
						return;
					}
					for (int c : cut)
						kind[c] = ROOM;
				}
			}
		}
		flat(cells);
	}

	private static int[] box(List<Integer> cells) {
		int[] b = { 16, 16, -1, -1 };
		for (int c : cells) {
			b[0] = Math.min(b[0], c / 16);
			b[1] = Math.min(b[1], c % 16);
			b[2] = Math.max(b[2], c / 16);
			b[3] = Math.max(b[3], c % 16);
		}
		return b;
	}

	private List<Integer> line(List<Integer> cells, boolean alongZ, int line) {
		List<Integer> cut = new ArrayList<>();
		for (int c : cells)
			if (kind[c] == ROOM && (alongZ ? c / 16 : c % 16) == line) {
				if (keep[c])
					return List.of();
				cut.add(c);
			}
		return cut;
	}

	/** Whether a room three cells each way fits in these cells: anything less is furnished into a blocked passage. */
	private static boolean roomy(List<Integer> cells) {
		int[] r = largestRect(cells);
		return r[2] - r[0] >= 2 && r[3] - r[1] >= 2;
	}

	/** A rectangle's worth as a room: its floor, and far less when it is narrower than three cells. */
	private static int worth(int w, int d) {
		return Math.min(w, d) >= 3 ? w * d * 8 : w * d;
	}

	/**
	 * A small bathroom set in a flat: its floor, the cells that become its walls, and its doorway ({@code out}: the
	 * cell before it, in the room it opens off; {@code in}: the cell inside).
	 */
	private record Bath(int x1, int z1, int x2, int z2, List<Integer> walls, int wall, int out, int in,
			boolean alongZ, double score) {
		boolean has(int c) {
			return c / 16 >= x1 && c / 16 <= x2 && c % 16 >= z1 && c % 16 <= z2;
		}

		/** The floor the flat has besides. */
		List<Integer> rest(List<Integer> cells) {
			List<Integer> rest = new ArrayList<>();
			for (int c : cells)
				if (!has(c) && !walls.contains(c))
					rest.add(c);
			return rest;
		}
	}

	/** What a small bathroom may measure; a strip one cell deep has the toilet at one end and the shower at the other. */
	private static final int[][] BATHS = { { 1, 3 }, { 1, 4 }, { 1, 5 }, { 1, 6 }, { 1, 7 }, { 2, 2 }, { 2, 3 }, { 2, 4 },
			{ 2, 5 }, { 2, 6 } };
	private static final int MIN_BESIDE_BATH = 12;

	/**
	 * Every place a small bathroom could have in a flat, the best first (the owner, 2026-12-28: "give the single room
	 * flats a small bathroom"; a flat of three rooms or more has one of its rooms for it). What is left must be one
	 * piece of floor with a room three cells deep in it, somewhere for the front door, and no new strip one cell wide.
	 * The best leaves the biggest room; one with a place for a basin too is worth five cells and a half of that, and
	 * an outside wall, with its windows, is rather left to the room.
	 */
	private List<Bath> baths(List<Integer> cells) {
		boolean[] mine = new boolean[256];
		for (int c : cells)
			mine[c] = true;
		List<Bath> out = new ArrayList<>();
		for (int[] size : BATHS)
			for (int turn = 0; turn < (size[0] == size[1] ? 1 : 2); turn++)
				for (int c : cells) {
					Bath bath = bath(cells, mine, c / 16, c % 16, size[turn], size[1 - turn]);
					if (bath != null)
						out.add(bath);
				}
		out.sort((a, b) -> a.score != b.score ? Double.compare(b.score, a.score)
				: Long.compare(mix(shape.seed ^ a.wall), mix(shape.seed ^ b.wall)));
		return out;
	}

	private Bath bath(List<Integer> cells, boolean[] mine, int x1, int z1, int w, int d) {
		int x2 = x1 + w - 1, z2 = z1 + d - 1;
		if (x2 > 15 || z2 > 15 || !mine[at(x2, z1)] || !mine[at(x1, z2)] || !mine[at(x2, z2)])
			return null;
		List<Integer> walls = new ArrayList<>();
		for (int x = x1 - 1; x <= x2 + 1; x++)
			for (int z = z1 - 1; z <= z2 + 1; z++) {
				boolean inside = x >= x1 && x <= x2 && z >= z1 && z <= z2, own = in(x, z) && mine[at(x, z)];
				if (inside && !own)
					return null;
				if (!inside && own)
					walls.add(at(x, z));
				if (!inside && !own && kindAt(x, z) == HALL)
					return null; // (a home on the ground has no wall between its floor and the stairs' mouth)
			}
		// in a corner of the flat, or right across it: not standing out into the floor
		if (walls.size() > w + d + 1 || cells.size() - w * d - walls.size() < MIN_BESIDE_BATH)
			return null;
		Bath bare = new Bath(x1, z1, x2, z2, walls, -1, -1, -1, false, 0);
		List<Integer> rest = bare.rest(cells);
		boolean[] left = new boolean[256];
		for (int c : rest)
			left[c] = true;
		for (int c : rest)
			if (strip(left, c) && !strip(mine, c))
				return null;
		int[] room = largestRect(rest);
		int rw = room[2] - room[0] + 1, rd = room[3] - room[1] + 1;
		if (rw < 3 || rd < 3 || rw * rd < MIN_BESIDE_BATH)
			return null;

		// its doorway: where the most can stand inside, the way in and the middle of the floor left free
		int best = 0, wall = -1, before = -1, inside = -1;
		boolean alongZ = false;
		for (int c : walls)
			for (int[] way : WAYS) {
				int ix = c / 16 + way[0], iz = c % 16 + way[1], ox = c / 16 - way[0], oz = c % 16 - way[1];
				if (!in(ix, iz) || !in(ox, oz) || !bare.has(at(ix, iz)) || !left[at(ox, oz)])
					continue;
				int pieces = standing(bare, at(ix, iz));
				if (pieces > best || pieces == best && wall >= 0
						&& Long.compare(mix(shape.seed + c), mix(shape.seed + wall)) < 0) {
					best = pieces;
					wall = c;
					before = at(ox, oz);
					inside = at(ix, iz);
					alongZ = way[0] != 0;
				}
			}
		if (best < 2)
			return null;
		for (int c : walls)
			kind[c] = WALL;
		boolean whole = pieces(rest).size() == 1 && (home ? doorsClear(mine, left) : !frontDoors(rest).isEmpty());
		for (int c : walls)
			kind[c] = ROOM;
		if (!whole)
			return null;

		int outer = 0; // its cells along the building's outside walls (an edge at 0 or 15 is a neighbour's)
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++)
				outer += (x == shape.x1 && x > 0 || x == shape.x2 && x < 15 ? 1 : 0)
						+ (z == shape.z1 && z > 0 || z == shape.z2 && z < 15 ? 1 : 0);
		double score = rw * rd + 0.25 * (rest.size() - rw * rd) + (best >= 3 ? 5.5 : 0) - Math.max(0, 16 - rw * rd)
				- 0.25 * outer;
		return new Bath(x1, z1, x2, z2, walls, wall, before, inside, alongZ, score);
	}

	/** Whether the floor inside each street door, a cell to each side and one further in, and before the stairs is left. */
	private boolean doorsClear(boolean[] mine, boolean[] left) {
		for (int side = 0; side < 4; side++) {
			int e = shape.entrances[side];
			if (e < 0)
				continue;
			int in = side % 2 == 0 ? 1 : -1;
			for (int[] d : side < 2 ? new int[][] { { 0, 0 }, { -1, 0 }, { 1, 0 }, { 0, in } }
					: new int[][] { { 0, 0 }, { 0, -1 }, { 0, 1 }, { in, 0 } }) {
				int x = e / 16 + d[0], z = e % 16 + d[1];
				if (in(x, z) && mine[at(x, z)] && !left[at(x, z)])
					return false;
			}
		}
		for (int a = 0; a <= 3; a++) {
			int c = cell(a, 2);
			if (c >= 0 && mine[c] && !left[c])
				return false;
		}
		return true;
	}

	/** Whether a cell of a floor lies in a strip one cell wide. */
	private static boolean strip(boolean[] floor, int c) {
		int x = c / 16, z = c % 16;
		return !(x > 0 && floor[c - 16] || x < 15 && floor[c + 16]) || !(z > 0 && floor[c - 1] || z < 15 && floor[c + 1]);
	}

	/** How many pieces could stand in a bathroom entered at {@code from}: cells beside those the way in keeps free. */
	private static int standing(Bath bath, int from) {
		return standing(bath.x1, bath.z1, bath.x2, bath.z2, from);
	}

	static int standing(int x1, int z1, int x2, int z2, int from) {
		boolean[] kept = new boolean[256];
		int x = from / 16, z = from % 16, mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
		kept[from] = true;
		while (x != mx || z != mz) {
			if (x != mx)
				x += x < mx ? 1 : -1;
			else
				z += z < mz ? 1 : -1;
			kept[at(x, z)] = true;
		}
		return beside(x1, z1, x2, z2, kept);
	}

	private static int beside(int x1, int z1, int x2, int z2, boolean[] kept) {
		int n = 0;
		for (int x = x1; x <= x2; x++)
			for (int z = z1; z <= z2; z++) {
				boolean by = false;
				for (int[] w : WAYS) {
					int nx = x + w[0], nz = z + w[1];
					by |= nx >= x1 && nx <= x2 && nz >= z1 && nz <= z2 && kept[at(nx, nz)];
				}
				if (by && !kept[at(x, z)])
					n++;
			}
		return n;
	}

	/** Puts a bathroom's walls and doorway in the flat, or takes them out again. */
	private void set(Bath bath, boolean there) {
		for (int c : bath.walls)
			kind[c] = there ? WALL : ROOM;
		keep[bath.out] = keep[bath.in] = there;
	}

	/**
	 * Gives a flat too small for a room of its own to be one a small bathroom, and cuts what is left into
	 * {@code want} rooms (one or two): where two can be had with the bathroom off the one the front door opens on, two;
	 * else one. Null, with nothing changed, where no bathroom fits.
	 */
	private Bath bathroom(List<Integer> cells, int want, List<int[]> inner) {
		List<Bath> baths = baths(cells);
		if (baths.isEmpty())
			return null;
		if (want >= 2)
			for (Bath bath : baths.subList(0, Math.min(baths.size(), 60))) {
				List<Integer> rest = bath.rest(cells);
				List<int[]> cuts = new ArrayList<>();
				set(bath, true);
				cutRooms(rest, 2, rest, cuts);
				for (List<Integer> part : pieces(rest))
					if (!cuts.isEmpty() && part.contains(bath.out) && !frontDoors(part).isEmpty()) {
						inner.addAll(cuts);
						return bath;
					}
				undo(rest, cuts);
				set(bath, false);
			}
		set(baths.get(0), true);
		return baths.get(0);
	}

	/** Takes the cuts of {@link #cutRooms} out of these cells again. */
	private void undo(List<Integer> cells, List<int[]> cuts) {
		for (int c : cells)
			kind[c] = ROOM;
		for (int[] d : cuts)
			keep[d[1]] = keep[d[2]] = false;
		cuts.clear();
	}

	/** One flat: cut into rooms, a door for each cut, the front door, a part for each room. */
	private void flat(List<Integer> cells) {
		int unit = units++;
		boolean store = !roomy(cells) || cells.size() < 16;
		int want = store ? 1
				: Math.max(1, Math.min(MAX_ROOMS, (int) Math.round(cells.size() / (double) shape.roomCells)));
		List<int[]> inner = new ArrayList<>(); // {wall cell, a cell one side, a cell the other, alongZ}
		boolean bathed = !store && cells.size() >= shape.bathCells;
		if (want >= 3 || !bathed)
			cutRooms(cells, want, cells, inner);
		// of three rooms or more one is the bathroom (parts); a flat of fewer has a small one set in it
		Bath bath = null;
		if (bathed && inner.size() < 2) {
			undo(cells, inner);
			bath = bathroom(cells, Math.min(2, want), inner);
			if (bath == null)
				cutRooms(cells, want, cells, inner);
			else
				inner.add(new int[] { bath.wall, bath.out, bath.in, bath.alongZ ? 1 : 0 });
		}

		int base = rooms.size();
		for (List<Integer> part : pieces(cells)) {
			Room room = new Room();
			room.unit = unit;
			room.cells = part.size();
			for (int c : part) {
				roomAt[c] = rooms.size();
				unitAt[c] = unit;
			}
			int[] rect = largestRect(part);
			room.x1 = rect[0];
			room.z1 = rect[1];
			room.x2 = rect[2];
			room.z2 = rect[3];
			rooms.add(room);
		}
		int count = rooms.size() - base, wet = bath == null ? -1 : roomAt[bath.in];

		// the front door goes to the room from which the rest are the fewest doors away
		List<int[]> fronts = frontDoors(cells);
		int bestRoom = -1, bestFar = 99;
		for (int r = base; r < base + count; r++) {
			boolean has = false;
			for (int[] f : fronts)
				has |= roomAt[f[1]] == r;
			if (!has || r == wet || bath != null && r != roomAt[bath.out])
				continue;
			int far = farthest(r, base, count, inner);
			if (far < bestFar || far == bestFar && rooms.get(r).cells > rooms.get(bestRoom).cells) {
				bestFar = far;
				bestRoom = r;
			}
		}
		List<int[]> mine = new ArrayList<>();
		for (int[] f : fronts)
			if (roomAt[f[1]] == bestRoom)
				mine.add(f);
		// a doorway away from the corners of the room where there is one
		List<int[]> clear = new ArrayList<>();
		for (int[] f : mine) {
			int x = f[1] / 16, z = f[1] % 16;
			boolean alongZ = f[2] == 1;
			if (kindAt(alongZ ? x : x + 1, alongZ ? z + 1 : z) == ROOM
					&& kindAt(alongZ ? x : x - 1, alongZ ? z - 1 : z) == ROOM)
				clear.add(f);
		}
		if (!clear.isEmpty())
			mine = clear;
		int[] front = mine.get((int) Long.remainderUnsigned(mix(shape.seed + unit * 0x9E3779B97F4A7C15L), mine.size()));
		doors.add(new Door(front[0] / 16, front[0] % 16, front[2] == 1, true, bestRoom, -1));

		// the rooms, outward from the front door
		boolean[] done = new boolean[count];
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(bestRoom);
		done[bestRoom - base] = true;
		while (!queue.isEmpty()) {
			int r = queue.poll();
			for (int[] d : inner) {
				int a = roomAt[d[1]], b = roomAt[d[2]];
				int next = a == r ? b : b == r ? a : -1;
				if (next < 0 || done[next - base])
					continue;
				done[next - base] = true;
				rooms.get(next).parent = r;
				rooms.get(r).children++;
				doors.add(new Door(d[0] / 16, d[0] % 16, d[3] == 1, false, next, r));
				queue.add(next);
			}
		}
		parts(base, count, bestRoom, wet);
		if (store)
			rooms.get(bestRoom).role = Role.STORE;
		ways(cells, front[0], front[1], base, List.of());
	}

	/**
	 * Marks the way from the front door ({@code frontWall}, -1 where the floor is entered from the chunk beside it;
	 * {@code start} is the first cell inside) to the far side of every other door of the flat, and the doors.
	 */
	void ways(List<Integer> cells, int frontWall, int start, int base, List<Integer> also) {
		boolean[] mine = new boolean[256];
		for (int c : cells)
			mine[c] = kind[c] == ROOM;
		List<Door> own = new ArrayList<>();
		for (Door d : doors)
			if (!d.front && d.room >= base)
				own.add(d);
		for (Door d : own)
			mine[at(d.x, d.z)] = true;
		int[] from = new int[256];
		java.util.Arrays.fill(from, -2);
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(start);
		from[start] = -1;
		int[] reached = new int[256]; // the order the walk reached each cell in: later is farther from the door
		int count = 0;
		while (!queue.isEmpty()) {
			int c = queue.poll();
			reached[c] = ++count;
			for (int[] w : WAYS) {
				int nx = c / 16 + w[0], nz = c % 16 + w[1];
				if (in(nx, nz) && mine[at(nx, nz)] && from[at(nx, nz)] == -2) {
					from[at(nx, nz)] = c;
					queue.add(at(nx, nz));
				}
			}
		}
		if (frontWall >= 0)
			way[frontWall] = way[start] = true;
		for (int cell : also)
			for (int c = cell, steps = 0; c >= 0 && from[c] != -2 && steps < 256; steps++, c = from[c])
				way[c] = true;
		for (Door d : own)
			for (int side = -1; side <= 1; side += 2) {
				int c = at(d.alongZ ? d.x + side : d.x, d.alongZ ? d.z : d.z + side);
				for (int steps = 0; c >= 0 && from[c] != -2 && steps < 256; steps++, c = from[c])
					way[c] = true;
			}
		// and on from its door to the middle of each room: a bed and a wardrobe just inside the door shut the
		// rest of a bedroom off (seen in the first worlds made)
		for (int r = base; r < rooms.size(); r++) {
			List<Room> middles = new ArrayList<>(List.of(rooms.get(r)));
			if (rooms.get(r).zones != null)
				middles.addAll(rooms.get(r).zones);
			for (Room room : middles) {
				int c = at((room.x1 + room.x2) / 2, (room.z1 + room.z2) / 2);
				for (int steps = 0; c >= 0 && from[c] != -2 && steps < 256; steps++, c = from[c])
					way[c] = true;
			}
		}
		// and to the far end of whatever of a room lies outside the rectangle it is furnished in (the strip two
		// cells deep beside a stairwell, an alcove): the furniture along the rectangle's edge shut it off
		boolean[] seen = new boolean[256];
		for (int first : cells) {
			if (seen[first] || kind[first] != ROOM || inRect(first))
				continue;
			int far = first;
			ArrayDeque<Integer> part = new ArrayDeque<>();
			part.add(first);
			seen[first] = true;
			while (!part.isEmpty()) {
				int c = part.poll();
				if (reached[c] > reached[far])
					far = c;
				for (int[] w : WAYS) {
					int nx = c / 16 + w[0], nz = c % 16 + w[1];
					if (in(nx, nz) && !seen[at(nx, nz)] && kind[at(nx, nz)] == ROOM
							&& roomAt[at(nx, nz)] == roomAt[first] && !inRect(at(nx, nz))) {
						seen[at(nx, nz)] = true;
						part.add(at(nx, nz));
					}
				}
			}
			for (int c = far, steps = 0; c >= 0 && from[c] != -2 && steps < 256; steps++, c = from[c])
				way[c] = true;
		}
	}

	/** Whether this floor is a large home's ({@link GrandPlan}). */
	public boolean isGrand() {
		return shape.grand;
	}

	/** Whether a room's cell is inside the rectangle the room is furnished in. */
	private boolean inRect(int c) {
		Room room = rooms.get(roomAt[c]);
		if (room.zones != null) {
			for (Room zone : room.zones)
				if (c / 16 >= zone.x1 && c / 16 <= zone.x2 && c % 16 >= zone.z1 && c % 16 <= zone.z2)
					return true;
			return false;
		}
		return c / 16 >= room.x1 && c / 16 <= room.x2 && c % 16 >= room.z1 && c % 16 <= room.z2;
	}

	private int farthest(int from, int base, int count, List<int[]> inner) {
		int[] far = new int[count];
		java.util.Arrays.fill(far, -1);
		far[from - base] = 0;
		ArrayDeque<Integer> queue = new ArrayDeque<>();
		queue.add(from);
		int most = 0;
		while (!queue.isEmpty()) {
			int r = queue.poll();
			for (int[] d : inner) {
				int a = roomAt[d[1]], b = roomAt[d[2]];
				int next = a == r ? b : b == r ? a : -1;
				if (next < 0 || far[next - base] >= 0)
					continue;
				far[next - base] = far[r - base] + 1;
				most = Math.max(most, far[next - base]);
				queue.add(next);
			}
		}
		return most;
	}

	/**
	 * Cuts these cells into {@code want} rooms, each cut a wall with one doorway in it. {@code flat} is the whole
	 * flat: a cut that would leave it with nowhere for a front door is not made.
	 */
	private void cutRooms(List<Integer> cells, int want, List<Integer> flat, List<int[]> inner) {
		if (want <= 1 || cells.size() < MIN_ROOM * 2 + 2)
			return;
		int[] box = box(cells);
		boolean xFirst = box[2] - box[0] >= box[3] - box[1];
		int first = want / 2;
		for (int pass = 0; pass < 2; pass++) {
			boolean alongZ = (pass == 0) == xFirst;
			int lo = alongZ ? box[0] : box[1], hi = alongZ ? box[2] : box[3];
			int target = lo + (int) Math.round((hi - lo + 1) * (double) first / want);
			for (int step = 0; step <= 2 * (hi - lo); step++) {
				int line = target + (step % 2 == 0 ? step / 2 : -(step + 1) / 2);
				if (line < lo + 2 || line > hi - 2)
					continue;
				List<Integer> cut = line(cells, alongZ, line);
				if (cut.isEmpty())
					continue;
				for (int c : cut)
					kind[c] = WALL;
				List<List<Integer>> parts = pieces(cells);
				int[] door = null;
				if (parts.size() == 2 && parts.get(0).size() >= MIN_ROOM && parts.get(1).size() >= MIN_ROOM
						&& roomy(parts.get(0)) && roomy(parts.get(1)) && !frontDoors(flat).isEmpty())
					door = innerDoor(cut, alongZ, flat.hashCode() * 31L + line);
				if (door != null) {
					inner.add(door);
					keep[door[1]] = keep[door[2]] = true;
					int a = Math.max(1, Math.min(want - 1,
							(int) Math.round(want * parts.get(0).size() / (double) (cells.size() - cut.size()))));
					cutRooms(parts.get(0), a, flat, inner);
					cutRooms(parts.get(1), want - a, flat, inner);
					return;
				}
				for (int c : cut)
					kind[c] = ROOM;
			}
		}
	}

	/** A doorway in a cut: a cell of it with floor both sides, picked by the seed. */
	private int[] innerDoor(List<Integer> cut, boolean alongZ, long salt) {
		List<int[]> spots = new ArrayList<>();
		for (int c : cut) {
			int x = c / 16, z = c % 16;
			int ax = alongZ ? x - 1 : x, az = alongZ ? z : z - 1, bx = alongZ ? x + 1 : x, bz = alongZ ? z : z + 1;
			if (kindAt(ax, az) == ROOM && kindAt(bx, bz) == ROOM)
				spots.add(new int[] { c, at(ax, az), at(bx, bz), alongZ ? 1 : 0 });
		}
		if (spots.isEmpty())
			return null;
		return spots.get((int) Long.remainderUnsigned(mix(shape.seed ^ salt), spots.size()));
	}

	/** What each room of a flat is, from where it lies behind the front door; {@code wet}: a small bathroom, or -1. */
	private void parts(int base, int count, int front, int wet) {
		if (wet >= 0)
			rooms.get(wet).role = Role.BATHROOM;
		if (count == (wet >= 0 ? 2 : 1)) {
			rooms.get(front).role = Role.STUDIO;
			return;
		}
		rooms.get(front).role = Role.LIVING;
		List<Integer> ends = new ArrayList<>(), through = new ArrayList<>();
		for (int r = base; r < base + count; r++)
			if (r != front && r != wet)
				(rooms.get(r).children == 0 ? ends : through).add(r);
		// a room others open off is never a bedroom: the kitchen, then a dining room
		through.sort((a, b) -> rooms.get(b).cells - rooms.get(a).cells);
		boolean kitchen = false;
		for (int r : through) {
			rooms.get(r).role = kitchen ? Role.DINING : Role.KITCHEN;
			kitchen = true;
		}
		// the rooms at the ends: the biggest a bedroom, the smallest of three or more rooms the bathroom, and a
		// kitchen before a second bedroom
		ends.sort((a, b) -> rooms.get(b).cells - rooms.get(a).cells);
		for (int i = 0; i < ends.size(); i++) {
			Room room = rooms.get(ends.get(i));
			if (i == 0)
				room.role = Role.BEDROOM;
			else if (i == ends.size() - 1 && count >= 3 && wet < 0)
				room.role = Role.BATHROOM;
			else if (!kitchen) {
				room.role = Role.KITCHEN;
				kitchen = true;
			} else
				room.role = Role.BEDROOM;
		}
	}

	/**
	 * The best rectangle made only of these cells, {x1, z1, x2, z2}: the largest three cells wide or more, and
	 * only when there is none, the largest of any width.
	 */
	static int[] largestRect(List<Integer> cells) {
		boolean[] mine = new boolean[256];
		for (int c : cells)
			mine[c] = true;
		int[] best = { cells.get(0) / 16, cells.get(0) % 16, cells.get(0) / 16, cells.get(0) % 16 };
		int bestArea = 1;
		for (int x1 = 0; x1 < 16; x1++)
			for (int z1 = 0; z1 < 16; z1++) {
				if (!mine[at(x1, z1)])
					continue;
				int zMax = 15;
				for (int x2 = x1; x2 < 16 && mine[at(x2, z1)]; x2++) {
					int z2 = z1;
					while (z2 + 1 <= zMax && mine[at(x2, z2 + 1)])
						z2++;
					zMax = z2;
					// every depth this width allows, not only the deepest: a shallower, wider room may be the better
					int area = worth(x2 - x1 + 1, zMax - z1 + 1);
					if (area > bestArea) {
						bestArea = area;
						best = new int[] { x1, z1, x2, zMax };
					}
				}
			}
		return best;
	}

	static long mix(long v) {
		v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
		v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
		return v ^ (v >>> 31);
	}

	/**
	 * What is wrong with the plan, as the players put it; empty when nothing is. Walks it as a player would: from
	 * the hall through doorways only. Every room must be reached, each flat entered by exactly one front door, no
	 * doorway may join two flats, no room may lie open to the hall or to another room except through a doorway,
	 * and nobody's way out may be through a bedroom or a bathroom.
	 */
	public List<String> check() {
		if (storage)
			return checkStorage();
		List<String> wrong = new ArrayList<>();
		boolean[] doorway = new boolean[256];
		for (Door d : doors)
			doorway[at(d.x, d.z)] = true;
		for (int x = 0; x < 16; x++)
			for (int z = 0; z < 16; z++) {
				if (kind[at(x, z)] != ROOM)
					continue;
				for (int[] w : WAYS) {
					int nx = x + w[0], nz = z + w[1];
					// (a lobby floor or a home on the ground is open to its stairs' mouth, never to the flights themselves)
					if (kindAt(nx, nz) == HALL && (!shape.lobbyFloor && !home || flight[at(nx, nz)]))
						wrong.add("a room lies open to the hall at " + x + "," + z);
					else if (kindAt(nx, nz) == ROOM && roomAt[at(nx, nz)] != roomAt[at(x, z)])
						wrong.add("two rooms lie open to each other at " + x + "," + z);
				}
			}
		int[] fronts = new int[units];
		for (Door d : doors) {
			if (kind[at(d.x, d.z)] != WALL)
				wrong.add("a doorway that is not in a wall at " + d.x + "," + d.z);
			int ax = d.alongZ ? d.x - 1 : d.x, az = d.alongZ ? d.z : d.z - 1;
			int bx = d.alongZ ? d.x + 1 : d.x, bz = d.alongZ ? d.z : d.z + 1;
			byte a = kindAt(ax, az), b = kindAt(bx, bz);
			if (d.front) {
				fronts[rooms.get(d.room).unit]++;
				if (!(a == HALL && b == ROOM || a == ROOM && b == HALL))
					wrong.add("a front door that is not between the hall and a room at " + d.x + "," + d.z);
				else if (roomAt[a == ROOM ? at(ax, az) : at(bx, bz)] != d.room)
					wrong.add("a front door into the wrong room at " + d.x + "," + d.z);
			} else if (a != ROOM || b != ROOM)
				wrong.add("an inner door that is not between two rooms at " + d.x + "," + d.z);
			else if (unitAt[at(ax, az)] != unitAt[at(bx, bz)])
				wrong.add("a doorway from one flat into another at " + d.x + "," + d.z);
		}
		// (a studio floor with no stairs of its own is entered from the chunk beside it: no door, nothing to walk)
		boolean loft = studio && (shape.stairs == null || shape.lobbyFloor || home);
		for (int u = 0; u < units; u++)
			if (fronts[u] != (loft ? 0 : 1))
				wrong.add("flat " + u + " has " + fronts[u] + " front doors");
		// the walk: in at each flat's front door, on through its own doorways, and every room of it must be met
		boolean[] met = new boolean[rooms.size()];
		if (loft)
			java.util.Arrays.fill(met, true);
		for (Door front : doors) {
			if (!front.front)
				continue;
			int unit = rooms.get(front.room).unit;
			boolean[] seen = new boolean[256];
			ArrayDeque<Integer> queue = new ArrayDeque<>();
			queue.add(at(front.x, front.z));
			seen[at(front.x, front.z)] = true;
			while (!queue.isEmpty()) {
				int c = queue.poll();
				int x = c / 16, z = c % 16;
				Door through = null;
				for (Door d : doors)
					if (d.x == x && d.z == z)
						through = d;
				for (int[] w : WAYS) {
					if (through != null && (w[0] != 0) != through.alongZ)
						continue; // a doorway is walked through, not along its wall
					int nx = x + w[0], nz = z + w[1];
					if (!in(nx, nz) || seen[at(nx, nz)])
						continue;
					boolean next = false;
					if (kind[at(nx, nz)] == ROOM && unitAt[at(nx, nz)] == unit) {
						met[roomAt[at(nx, nz)]] = true;
						next = true;
					} else if (kind[at(nx, nz)] == WALL)
						for (Door d : doors)
							next |= !d.front && d.x == nx && d.z == nz && (w[0] != 0) == d.alongZ;
					if (next) {
						seen[at(nx, nz)] = true;
						queue.add(at(nx, nz));
					}
				}
			}
		}
		for (int r = 0; r < rooms.size(); r++)
			if (!met[r])
				wrong.add("room " + r + " cannot be walked to from its flat's front door");
		for (int r = 0; r < rooms.size(); r++) {
			Room room = rooms.get(r);
			int steps = 0, p = r;
			while (rooms.get(p).parent >= 0 && steps++ < 16)
				p = rooms.get(p).parent;
			if (steps >= 16 || rooms.get(p).role != Role.LIVING && rooms.get(p).role != Role.STUDIO
					&& rooms.get(p).role != Role.STORE && rooms.get(p).role != Role.FOYER)
				wrong.add("room " + r + " has no way to a front door");
			// (a large home's bedroom has its own bathroom and its wardrobe off it: nobody else's way is through it)
			boolean own = shape.grand && room.role == Role.BEDROOM;
			if (own)
				for (Room other : rooms)
					own &= other.parent != r || other.role == Role.BATHROOM || other.role == Role.WARDROBE;
			if (room.children > 0 && (room.role == Role.BEDROOM || room.role == Role.BATHROOM) && !own)
				wrong.add("the way out of a room is through a " + room.role + " (room " + r + ")");
			if (room.role == null)
				wrong.add("room " + r + " is nothing");
		}
		for (Room room : rooms)
			if (room.role != Role.STORE && room.role != Role.BATHROOM && room.role != Role.WARDROBE && room.role != Role.FOYER
					&& (room.x2 - room.x1 < 2 || room.z2 - room.z1 < 2))
				wrong.add("a room narrower than three cells that is lived in");
			else if (room.role == Role.BATHROOM && beside(room.x1, room.z1, room.x2, room.z2, way) < 2)
				wrong.add("a bathroom with no place for a toilet and a shower");
		for (Room room : rooms)
			if (room.zones != null)
				for (Room zone : room.zones) {
					if (zone.role == null)
						wrong.add("a zone that is nothing");
					if (!way[at((zone.x1 + zone.x2) / 2, (zone.z1 + zone.z2) / 2)])
						wrong.add("a zone whose middle the kept way does not reach");
				}
		for (Door d : doors) {
			int a = at(d.alongZ ? d.x - 1 : d.x, d.alongZ ? d.z : d.z - 1);
			int b = at(d.alongZ ? d.x + 1 : d.x, d.alongZ ? d.z : d.z + 1);
			if (!way[at(d.x, d.z)] || kind[a] == ROOM && !way[a] || kind[b] == ROOM && !way[b])
				wrong.add("a door the kept way does not reach at " + d.x + "," + d.z);
		}
		for (Room room : rooms)
			if (!way[at((room.x1 + room.x2) / 2, (room.z1 + room.z2) / 2)])
				wrong.add("a room whose middle the kept way does not reach");
		if (!porches && !joined())
			wrong.add("the hall is in pieces");
		if (porches && !porchesServe())
			wrong.add("a street door that leads to no one's front door");
		if (shape.entrances != null && !studio)
			for (int e : shape.entrances)
				if (e >= 0 && kind[e] != HALL)
					wrong.add("a street door that does not open on the hall");
		if (home)
			checkHome(wrong);
		return wrong;
	}

	/** A home on the ground: from each street door every cell of it, its bathroom and the stairs' mouth are walked to. */
	private void checkHome(List<String> wrong) {
		boolean any = false;
		for (int e : shape.entrances) {
			if (e < 0)
				continue;
			any = true;
			if (kind[e] != ROOM && kind[e] != HALL || flight[e] || !way[e] && kind[e] == ROOM) {
				wrong.add("a street door that does not open on the home behind it");
				continue;
			}
			boolean[] seen = new boolean[256];
			ArrayDeque<Integer> queue = new ArrayDeque<>();
			queue.add(e);
			seen[e] = true;
			while (!queue.isEmpty()) {
				int c = queue.poll();
				Door through = null;
				for (Door d : doors)
					if (at(d.x, d.z) == c)
						through = d;
				for (int[] w : WAYS) {
					int nx = c / 16 + w[0], nz = c % 16 + w[1];
					if (!in(nx, nz) || seen[at(nx, nz)] || flight[at(nx, nz)] || through != null && (w[0] != 0) != through.alongZ)
						continue;
					boolean next = kind[at(nx, nz)] == ROOM || kind[at(nx, nz)] == HALL;
					for (Door d : doors)
						next |= d.x == nx && d.z == nz && (w[0] != 0) == d.alongZ;
					if (next) {
						seen[at(nx, nz)] = true;
						queue.add(at(nx, nz));
					}
				}
			}
			for (int c = 0; c < 256; c++)
				if (kind[c] == ROOM && !seen[c]) {
					wrong.add("a part of the home its street door does not lead to");
					break;
				}
			if (lobbyAt >= 0 && !seen[lobbyAt])
				wrong.add("stairs its street door does not lead to");
		}
		if (!any)
			wrong.add("a home on the ground with no street door");
	}

	private Role partAt(int c) {
		Room room = rooms.get(roomAt[c]);
		if (room.zones != null)
			for (Room zone : room.zones)
				if (c / 16 >= zone.x1 && c / 16 <= zone.x2 && c % 16 >= zone.z1 && c % 16 <= zone.z2)
					return zone.role;
		return room.role;
	}

	/** The plan as text, north at the top: # wall, . hall, a letter for each room's part, + a doorway. */
	public String picture() {
		StringBuilder out = new StringBuilder();
		boolean[] doorway = new boolean[256];
		for (Door d : doors)
			doorway[at(d.x, d.z)] = true;
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int c = at(x, z);
				out.append(doorway[c] ? '+'
						: kind[c] == OUT ? ' '
								: kind[c] == WALL ? '#'
										: kind[c] == HALL ? (shape.core != null && shape.core[c] ? 'x' : '.')
												: "sLKBbDRMWcywf".charAt(partAt(c).ordinal()));
			}
			out.append('\n');
		}
		return out.toString();
	}
}
