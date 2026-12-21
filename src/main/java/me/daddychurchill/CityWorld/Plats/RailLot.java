package me.daddychurchill.CityWorld.Plats;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

/**
 * A chunk of flat ground kept for a railway of CityWorld's own land (8.0, {@code worldgen/CountryRail}): the strip a
 * line runs along, or a station. The lot itself is only the ground as the land has it, under grass; the track, the
 * platforms and everything else of the line are drawn over it after the chunk's own decoration
 * ({@code worldgen/CountryRailDrawing}), as they are over the wild land and the streets the line crosses. It is a
 * structure to the plan, so no building, schematic or tree is put on it.
 */
public class RailLot extends IsolatedLot {

	public RailLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		style = LotStyle.STRUCTURE;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new RailLot(platmap, chunkX, chunkZ);
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return 0;
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		return blockYs.getBlockY(x, z);
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {
		// the land's own flat ground
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {
		// grass (or the biome's own cover), no trees: the line is drawn over it
		// (nothing grows beside the line through an industrial district: its verge is bare, behind a metal fence)
		if (!(context instanceof me.daddychurchill.CityWorld.Context.IndustrialContext))
			generateSurface(generator, chunk, false);
		// through a town the line is up on its viaduct, and the arches and what stands in them are this lot's own
		// building: drawn here, so that what follows a lot's drawing (decay, overgrowth, a pack's spawns) follows it
		if (generator.countryRail != null)
			me.daddychurchill.CityWorld.worldgen.CountryRailDrawing.drawLot(generator.countryRail, generator, chunk);
	}

	@Override
	public String getInteriorDescription() {
		return "railway";
	}
}
