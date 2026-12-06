package me.daddychurchill.CityWorld.Rooms.Populators;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Plugins.RoomProvider;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * A kind of interior made only of room files (7.4): a building kind names it for a floor ({@code "floors":
 * ["yourpack:lab"]}) and every {@code cityworld:room} file whose {@code for} names it may be drawn there. It has no
 * rooms of its own, so CityWorld's never compete with the files; a room no file fits is left bare for the second
 * pass to dress (RoomFiles.drawGridRoom is asked first, by FinishedBuildingLot.drawInteriorRoom).
 */
public class FileRooms extends RoomProvider {

    private static final Map<String, FileRooms> MADE = new ConcurrentHashMap<>();

    /** The one for a name, so a floor's chunks share it. */
    public static FileRooms of(String use) {
        return MADE.computeIfAbsent(use, FileRooms::new);
    }

    private final String use;

    private FileRooms(String use) {
        this.use = use;
    }

    /** The name room files answer to. */
    public String use() {
        return use;
    }

    @Override
    public void drawFixtures(CityWorldGenerator generator, RealBlocks chunk, Odds odds, int floor, int x, int y, int z,
            int width, int height, int depth, BlockFace sideWithWall, Material materialWall, Material materialGlass) {
        // no room of its own: the files had their turn
    }
}
