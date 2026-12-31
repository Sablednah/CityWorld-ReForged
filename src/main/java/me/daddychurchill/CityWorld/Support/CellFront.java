package me.daddychurchill.CityWorld.Support;

import java.util.function.IntPredicate;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Rooms.CellRoom;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The front of a police cell (8.2, in worlds made with it): bars from the floor to the ceiling, an iron door in them
 * and a lever beside it.
 *
 * <p>The owner, 2026-12-30: "the didgy police cel bars that connect in middle - and the iron door thats on an edge. we can
 * fig this will our own cell bars that sit at the edge of the block like the door." The game's bars stand in the middle
 * of their block and a closed door at its edge, so the two never met. A pack's bars ({@code #cityworld:fittings/cell_bars},
 * empty as shipped: the game's iron bars) stand along the side of the block their {@code facing} names, which is where the
 * leaf of the door hangs ({@code #cityworld:fittings/cell_door}, else an iron door).
 */
public final class CellFront {

	private CellFront() {
	}

	private static final Material IRON_DOOR = Material.of("minecraft:iron_door"), LEVER = Material.of("minecraft:lever");

	/** A building's own bars and its cells' doors. */
	public record Kit(Material bars, Material door) {
	}

	/** {@code building}: what is the same all through one building. */
	public static Kit kit(CityWorldGenerator generator, long building) {
		if (!generator.flatWalls)
			return new Kit(Material.IRON_BARS, IRON_DOOR);
		long seed = RoomFiles.mix(generator.getWorldSeed(), 0x63656C6CL, building);
		// (each from a dice of its own: a pack's second bars bring the second door with them)
		return new Kit(MaterialTags.pick(MaterialTags.FITTINGS_CELL_BARS, new Odds(seed), Material.IRON_BARS),
				MaterialTags.pick(MaterialTags.FITTINGS_CELL_DOOR, new Odds(seed), IRON_DOOR));
	}

	/**
	 * Bars in the cells {@code from..to} of a line where {@code barred} says so, and the door at {@code door}.
	 *
	 * @param alongZ whether the line runs along z, at x {@code line} (else along x, at z {@code line})
	 * @param out    the side a cell is come to from
	 */
	public static void draw(RealBlocks chunk, Kit kit, boolean alongZ, int line, int from, int to, int door, BlockFace out,
			int y1, int y2, IntPredicate barred) {
		for (int k = from; k <= to; k++)
			if (k != door && barred.test(k))
				bars(chunk, kit.bars, alongZ ? line : k, y1, y2, alongZ ? k : line, out);
		int dx = alongZ ? line : door, dz = alongZ ? door : line;
		chunk.setBlocks(dx, y1, y1 + 2, dz, Material.AIR);
		bars(chunk, kit.bars, dx, y1 + 2, y2, dz, out);
		chunk.setDoor(dx, y1, dz, kit.door, out);
		// (bars placed in generation know no neighbour: each stood as a post until these were joined)
		for (int k = from; k <= to; k++)
			for (int y = y1; y < y2; y++)
				if (chunk.getActualBlock(alongZ ? line : k, y, alongZ ? k : line).getBlockData().getBlock() instanceof IronBarsBlock)
					chunk.reconnect(alongZ ? line : k, y, alongZ ? k : line);
		for (int way = -1; way <= 1; way += 2)
			if (door + way >= 0 && door + way <= 15) // ...and run up to the door, which bars do not do of themselves
				CellRoom.joinToDoor(chunk, dx + (alongZ ? 0 : way), y1, dz + (alongZ ? way : 0), dx, dz);
	}

	private static void bars(RealBlocks chunk, Material bars, int x, int y1, int y2, int z, BlockFace out) {
		boolean edge = bars.getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING);
		for (int y = y1; y < y2; y++)
			if (edge)
				chunk.setBlock(x, y, z, bars, out, "shape", "straight");
			else
				chunk.setBlock(x, y, z, bars);
	}

	/**
	 * A lever that opens the door, on its outer side: on the wall beside it where there is one, else one of the bars beside
	 * it is made a piece of {@code wall} for it, else it is over the door. False where nobody could reach it.
	 */
	public static boolean lever(RealBlocks chunk, boolean alongZ, int line, int door, BlockFace out, int y1, Material wall) {
		for (int pass = 0; pass < 2; pass++)
			for (int way = -1; way <= 1; way += 2) {
				int x = alongZ ? line : door + way, z = alongZ ? door + way : line;
				int ox = x + out.getModX(), oz = z + out.getModZ();
				if (!in(x, z) || !in(ox, oz) || !chunk.isEmpty(ox, y1 + 1, oz) || !chunk.isEmpty(ox, y1, oz))
					continue;
				if (pass == 0 ? !chunk.isWallBacking(x, y1 + 1, z, out)
						: !barsAt(chunk, x, y1 + 1, z))
					continue;
				if (pass == 1)
					for (int y = y1; barsAt(chunk, x, y, z); y++)
						chunk.setBlock(x, y, z, wall);
				hang(chunk, ox, y1 + 1, oz, out);
				return true;
			}
		int x = alongZ ? line : door, z = alongZ ? door : line, ox = x + out.getModX(), oz = z + out.getModZ();
		if (!in(ox, oz) || !chunk.isEmpty(ox, y1 + 2, oz))
			return false;
		chunk.setBlock(x, y1 + 2, z, wall);
		hang(chunk, ox, y1 + 2, oz, out);
		return true;
	}

	private static boolean in(int x, int z) {
		return x >= 0 && x <= 15 && z >= 0 && z <= 15;
	}

	private static boolean barsAt(RealBlocks chunk, int x, int y, int z) {
		BlockState there = chunk.getActualBlock(x, y, z).getBlockData();
		return there.getBlock() instanceof IronBarsBlock || there.is(MaterialTags.FITTINGS_CELL_BARS);
	}

	private static void hang(RealBlocks chunk, int x, int y, int z, BlockFace out) {
		chunk.setBlock(x, y, z, LEVER, out, "face", "wall");
	}
}
