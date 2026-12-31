package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plats.FinishedBuildingLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithCubicles;
import me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithLounges;
import me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithNothing;
import me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithRandom;
import me.daddychurchill.CityWorld.Rooms.Populators.OfficeWithRooms;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.SupportBlocks;

public class OfficeBuildingLot extends FinishedBuildingLot {

	@Override
	protected boolean stripLit() {
		return contentStyle != ContentStyle.APARTMENTS;
	}


	private static final RoomProvider contentsEmpty = new OfficeWithNothing();
	private static final RoomProvider contentsRandom = new OfficeWithRandom();
	private static final RoomProvider contentsCubes = new OfficeWithCubicles();
	private static final RoomProvider contentsRooms = new OfficeWithRooms();
	private static final RoomProvider contentsLounges = new OfficeWithLounges();
	private static final RoomProvider contentsFlats =
			new me.daddychurchill.CityWorld.Rooms.Populators.ApartmentWithFlats();

	public enum ContentStyle {
		RANDOM, EMPTY, OFFICES, CUBICLES, APARTMENTS
	}

	protected ContentStyle contentStyle;

	public OfficeBuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		this(platmap, chunkX, chunkZ, false);
	}

	/** {@code residential} forces an apartment tower — the city planner deals some out directly
	 *  (upstream even had a commented-out ApartmentBuildingLot; this is that wish, granted). */
	public OfficeBuildingLot(PlatMap platmap, int chunkX, int chunkZ, boolean residential) {
		super(platmap, chunkX, chunkZ);

		rounded = false;
		contentStyle = residential ? ContentStyle.APARTMENTS : pickContentStyle();
		flatWalls = platmap.generator.flatWalls;
		flatsPlanned = platmap.generator.getSettings().interiors.flats().planned();
		flatStudios = platmap.generator.getSettings().interiors.flats().studios();
		flatLobbies = platmap.generator.getSettings().interiors.flats().lobbies();
		offices = platmap.generator.getSettings().interiors.offices();
		studioStairs();
		// now and then an office block built round an atrium (it only opens where the building is 2x2 or bigger). Not a
		// block of flats whose floors are planned: the plan has no hall round a void, and one in five of the blocks that
		// rolled flats kept the old grid for this, opened or not (the owner, 2026-12-31). The dice is thrown all the same.
		boolean open = !residential && chunkOdds.playOdds(me.daddychurchill.CityWorld.Support.Odds.oddsSomewhatUnlikely);
		atrium = open && !(flatWalls && flatsPlanned && contentStyle == ContentStyle.APARTMENTS);
	}

	/** Whether this world's flats are always walled (made with 8.2 or later): see {@link #getFloorsInteriorStyle}. */
	private final boolean flatWalls;

	/**
	 * A floor of flats has walls and rooms whatever the building rolled (8.2). {@link #calculateOptions} below was
	 * meant to see to that and never did: the lot's constructor runs it before {@code contentStyle} is set, so a
	 * third of the apartment blocks were furnished as flats on open floors of columns, a bed beside a stranger's
	 * kitchen (measured: 5 chunks of 15; players' reports, 2026-12-27). The lobby keeps the building's own style; a
	 * block of one storey has flats there instead.
	 * Only in a world made with 8.2 or later: a half-built block in an older world goes on as it began.
	 */
	@Override
	protected InteriorStyle getFloorsInteriorStyle(int floor) {
		if (flatWalls && contentStyle == ContentStyle.APARTMENTS && (floor >= 1 || height == 1))
			return InteriorStyle.WALLS_OFFICES;
		return super.getFloorsInteriorStyle(floor);
	}

	private final boolean flatsPlanned;
	private final boolean flatStudios;
	private final boolean flatLobbies;

	@Override
	protected boolean plansLobbies() {
		return flatLobbies;
	}

	/** A block of flats that may have studio floors has stairs entered and left at one end (8.2). */
	private void studioStairs() {
		if (flatWalls && flatsPlanned && (flatStudios || flatLobbies) && contentStyle == ContentStyle.APARTMENTS
				|| plansWork())
			oneSidedStairs();
	}

	// ---- 8.2: the floors of an office building, planned (Support/OfficePlan) ----------------------------------

	private final me.daddychurchill.CityWorld.worldgen.WorkplaceSettings.Offices offices;

	/** An office building in a world made with 8.2; not a vacant one, nor a block of flats. */
	@Override
	protected boolean plansWork() {
		return flatWalls && offices.planned() && !rounded && (contentStyle == ContentStyle.OFFICES
				|| contentStyle == ContentStyle.CUBICLES || contentStyle == ContentStyle.RANDOM);
	}

	@Override
	protected boolean worksLobby(int floor, me.daddychurchill.CityWorld.Support.Surroundings heights) {
		return me.daddychurchill.CityWorld.Plats.WorkFloors.lobby(this, offices, floor, heights);
	}

	@Override
	protected me.daddychurchill.CityWorld.Support.FloorGrid planWork(CityWorldGenerator generator,
			me.daddychurchill.CityWorld.Support.RealBlocks chunk, me.daddychurchill.CityWorld.Plats.WorkFloors.Site site) {
		return me.daddychurchill.CityWorld.Plats.WorkFloors.office(generator, this, chunk, site, offices,
				contentStyle == ContentStyle.CUBICLES, contentStyle == ContentStyle.OFFICES);
	}

	@Override
	protected boolean plansStudios() {
		return flatStudios;
	}

	/**
	 * A block of flats in a world made with 8.2 has its floors planned ({@code treasures.interiors.flats.planned}):
	 * a hall from the stairs, a front door for each flat. Not one with rounded corners or an atrium, which the plan
	 * does not know: an office building has never the first, and such a block never the second.
	 */
	@Override
	protected boolean plansFlats() {
		return flatWalls && flatsPlanned && contentStyle == ContentStyle.APARTMENTS && !rounded && !atrium;
	}

	@Override
	public String getInteriorDescription() {
		return switch (contentStyle) {
		case APARTMENTS -> "Apartments";
		case CUBICLES -> "Office cubicles";
		case OFFICES -> "Offices";
		case RANDOM -> "Offices (mixed)";
		case EMPTY -> "Vacant";
		};
	}

	@Override
	protected void calculateOptions(me.daddychurchill.CityWorld.Context.DataContext context) {
		super.calculateOptions(context);
		// residential towers must draw rooms — a tower that rolled COLUMNS_ONLY would silently
		// have no flats at all (the same trap that kept government buildings empty)
		if (contentStyle == ContentStyle.APARTMENTS)
			interiorStyle = InteriorStyle.WALLS_OFFICES;
	}

	private ContentStyle pickContentStyle() {
		switch (chunkOdds.getRandomInt(10)) {
		case 1:
		case 2:
		case 3:
			return ContentStyle.OFFICES;
		case 4:
		case 5:
		case 6:
			return ContentStyle.CUBICLES;
		case 7:
		case 8:
			return ContentStyle.RANDOM;
		case 9:
			return ContentStyle.APARTMENTS;
		default:
			// residential towers: apartment blocks were never a thing before the interiors round
			return chunkOdds.flipCoin() ? ContentStyle.APARTMENTS : ContentStyle.EMPTY;
		}
	}

	@Override
	public RoomProvider roomProviderForFloor(CityWorldGenerator generator, SupportBlocks chunk, int floor, int floorY) {
		switch (contentStyle) {
		case APARTMENTS:
			// ground floor is the lobby; everything above is flats
			return floor == 0 && !(flatWalls && height == 1) ? contentsLounges : contentsFlats;
		case OFFICES:
			switch (chunkOdds.getRandomInt(10)) {
			case 1:
			case 2:
				return contentsLounges;
			case 3:
				return contentsEmpty;
			default:
				return contentsRooms;
			}
		case CUBICLES:
			switch (chunkOdds.getRandomInt(10)) {
			case 1:
			case 2:
				return contentsLounges;
			case 3:
				return contentsEmpty;
			default:
				return contentsCubes;
			}
		case RANDOM:
			switch (chunkOdds.getRandomInt(10)) {
			case 1:
			case 2:
			case 3:
				return contentsCubes;
			case 4:
			case 5:
			case 6:
				return contentsRooms;
			case 7:
				return contentsLounges;
			case 8:
				return contentsEmpty;
			default:
				return contentsRandom;
			}
		default:
			return contentsEmpty;
		}
	}

	@Override
	public boolean makeConnected(PlatLot relative) {
		boolean result = super.makeConnected(relative);

		// other bits
		if (result && relative instanceof OfficeBuildingLot) {
			OfficeBuildingLot relativebuilding = (OfficeBuildingLot) relative;

			// any other bits
			contentStyle = relativebuilding.contentStyle;
			studioStairs();
		}

		return result;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new OfficeBuildingLot(platmap, chunkX, chunkZ);
	}

}
