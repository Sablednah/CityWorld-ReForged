package me.daddychurchill.CityWorld.Rooms.Populators;

import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.CellRoom;
import me.daddychurchill.CityWorld.Rooms.DeskAdminRoom;
import me.daddychurchill.CityWorld.Rooms.LockerRoom;

/** A custody floor: holding cells, a desk for whoever watches them, lockers. */
public class StationWithCells extends RoomProvider {

	public StationWithCells() {
		super();
		roomTypes.add(new CellRoom());
		roomTypes.add(new CellRoom());
		roomTypes.add(new CellRoom());
		roomTypes.add(new DeskAdminRoom());
		roomTypes.add(new LockerRoom());
	}
}
