package me.daddychurchill.CityWorld.Rooms.Populators;

import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Rooms.BedNookRoom;
import me.daddychurchill.CityWorld.Rooms.LockerRoom;
import me.daddychurchill.CityWorld.Rooms.LoungeKitchenetteRoom;
import me.daddychurchill.CityWorld.Rooms.LoungeTVRoom;
import me.daddychurchill.CityWorld.Rooms.LoungeTableRoom;

/** A watch's quarters over a station: bunks, lockers, a kitchenette, a table and somewhere to sit. */
public class StationWithBunks extends RoomProvider {

	public StationWithBunks() {
		super();
		roomTypes.add(new BedNookRoom());
		roomTypes.add(new BedNookRoom());
		roomTypes.add(new BedNookRoom());
		roomTypes.add(new LockerRoom());
		roomTypes.add(new LoungeKitchenetteRoom());
		roomTypes.add(new LoungeTableRoom());
		roomTypes.add(new LoungeTVRoom());
	}
}
