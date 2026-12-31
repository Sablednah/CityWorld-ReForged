package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.FinishedBuildingLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.Populators.LibraryWithAllBooks;
import me.daddychurchill.CityWorld.Rooms.Populators.LibraryWithLounges;
import me.daddychurchill.CityWorld.Rooms.Populators.LibraryWithMostlyBooks;
import me.daddychurchill.CityWorld.Rooms.Populators.LibraryWithNoBooks;
import me.daddychurchill.CityWorld.Rooms.Populators.LibraryWithRandom;
import me.daddychurchill.CityWorld.Rooms.Populators.LibraryWithSomeBooks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.SupportBlocks;

public class LibraryBuildingLot extends FinishedBuildingLot {

	private static final RoomProvider contentsRandom = new LibraryWithRandom();
	private static final RoomProvider contentsNoBooks = new LibraryWithNoBooks();
	private static final RoomProvider contentsSomeBooks = new LibraryWithSomeBooks();
	private static final RoomProvider contentsMostlyBooks = new LibraryWithMostlyBooks();
	private static final RoomProvider contentsAllBooks = new LibraryWithAllBooks();
	private static final RoomProvider contentsLounges = new LibraryWithLounges();

	public LibraryBuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		planned = platmap.generator.flatWalls && platmap.generator.getSettings().interiors.civic().planned();
		if (planned)
			oneSidedStairs();
	}

	/**
	 * 8.2: whether a library's floors are planned (Support/CivicPlan): rows of shelves with a walk between them, tables
	 * to read at, a desk by the door ({@code treasures.interiors.civic.planned}).
	 */
	private final boolean planned;

	/** Whether this lot is a library: what a building to let has of this class is its stairs. */
	protected boolean isLibrary() {
		return true;
	}

	@Override
	protected boolean plansWork() {
		return planned && isLibrary();
	}

	@Override
	protected me.daddychurchill.CityWorld.Support.FloorGrid planWork(CityWorldGenerator generator, me.daddychurchill.CityWorld.Support.RealBlocks chunk,
			me.daddychurchill.CityWorld.Plats.WorkFloors.Site site) {
		return me.daddychurchill.CityWorld.Plats.WorkFloors.civic(generator, this, chunk, site,
				me.daddychurchill.CityWorld.Support.CivicPlan.Use.LIBRARY);
	}

	@Override
	public RoomProvider roomProviderForFloor(CityWorldGenerator generator, SupportBlocks chunk, int floor, int floorY) {
		if (floor == 0)
			return contentsLounges;
		else
			switch (chunkOdds.getRandomInt(5)) {
			case 1:
				return contentsNoBooks;
			case 2:
				return contentsSomeBooks;
			case 3:
				return contentsMostlyBooks;
			case 4:
				return contentsAllBooks;
			default:
				return contentsRandom;
			}
	}

	@Override
	protected InteriorStyle getFloorsInteriorStyle(int floor) {
		if (floor == 0)
			return InteriorStyle.COLUMNS_OFFICES;
		else
			return super.getFloorsInteriorStyle(floor);
	}

	@Override
	protected InteriorStyle pickInteriorStyle() {
		switch (chunkOdds.getRandomInt(10)) {
		case 1:
		case 2:
		case 3:
		case 4:
		case 5:
		case 6:
		case 7:
		case 8:
			return InteriorStyle.COLUMNS_OFFICES;
		case 9:
		default:
			return InteriorStyle.COLUMNS_ONLY;
		}
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new LibraryBuildingLot(platmap, chunkX, chunkZ);
	}

}
