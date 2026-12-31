package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.Populators.EmptyWithRooms;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.SupportBlocks;

public class EmptyBuildingLot extends LibraryBuildingLot {

	private static final RoomProvider contentsRooms = new EmptyWithRooms();

	public EmptyBuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		// TODO Auto-generated constructor stub
	}

	/**
	 * Whether this lot is part of a library. This class extends the library's, so a library dealt beside a building
	 * to let is joined to it: one building, its back to let and its front full of books, with one name for both
	 * (the owner's, 2026-12-29). From 8.2 the whole of such a building is the library. The plan is the same either way.
	 */
	private boolean library;

	@Override
	public PlatLot validateLot(PlatMap platmap, int platX, int platZ) {
		library = platmap.generator.flatWalls && joinsLibrary(platmap, platX, platZ);
		return super.validateLot(platmap, platX, platZ);
	}

	/** Whether any of the chunks this building stands on was dealt as a library. */
	private boolean joinsLibrary(PlatMap platmap, int platX, int platZ) {
		boolean[][] seen = new boolean[PlatMap.Width][PlatMap.Width];
		java.util.ArrayDeque<int[]> open = new java.util.ArrayDeque<>();
		open.add(new int[] { platX, platZ });
		seen[platX][platZ] = true;
		while (!open.isEmpty()) {
			int[] at = open.poll();
			PlatLot here = platmap.getLot(at[0], at[1]);
			for (int[] d : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
				int x = at[0] + d[0], z = at[1] + d[1];
				if (!platmap.inBounds(x, z) || seen[x][z] || !(platmap.getLot(x, z) instanceof LibraryBuildingLot next)
						|| !here.isConnected(next))
					continue;
				if (!(next instanceof EmptyBuildingLot))
					return true;
				seen[x][z] = true;
				open.add(new int[] { x, z });
			}
		}
		return false;
	}

	/** Whether this is a building to let, and not the rest of a library. */
	public boolean isToLet() {
		return !library;
	}

	@Override
	protected boolean isLibrary() {
		return library;
	}

	@Override
	public RoomProvider roomProviderForFloor(CityWorldGenerator generator, SupportBlocks chunk, int floor, int floorY) {
		return library ? super.roomProviderForFloor(generator, chunk, floor, floorY) : contentsRooms;
	}

	@Override
	public String getInteriorDescription() {
		if (library)
			return super.getInteriorDescription();
		return "Vacant"; // shows in F3, keeps the basement dark, and earns a FOR SALE sign
	}

	@Override
	protected InteriorStyle getFloorsInteriorStyle(int floor) {
		if (library)
			return super.getFloorsInteriorStyle(floor);
		int range = height / 4;
		if (floor < range)
			return InteriorStyle.WALLS_OFFICES;
		else if (floor < range * 2)
			return InteriorStyle.WALLS_ONLY;
		else if (floor < range * 3)
			return InteriorStyle.COLUMNS_OFFICES;
		else
			return InteriorStyle.COLUMNS_ONLY;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new EmptyBuildingLot(platmap, chunkX, chunkZ);
	}
}
