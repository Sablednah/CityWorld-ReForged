package me.daddychurchill.CityWorld.Plats.Rural;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.IsolatedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.Gardens;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import me.daddychurchill.CityWorld.compat.Material;

/**
 * A back yard (8.2): a lot in the middle of a block of houses, behind one of them or halved between two, fenced
 * and laid out by {@link Gardens}. A neighbourhood makes them of the lots that touch a house and no road
 * ({@code cities.lots.gardens.backYards}); without it such a lot is wild ground.
 */
public class GardenLot extends IsolatedLot {

	public GardenLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);

		style = LotStyle.STRUCTURE;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new GardenLot(platmap, chunkX, chunkZ);
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return generator.streetLevel;
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		return generator.streetLevel + DataContext.FloorHeight * 3 + 1;
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {
		// level with the houses round it
		chunk.airoutLayer(generator, generator.streetLevel + 1, DataContext.FloorHeight * 2, 2, true);
		if (generator.getSettings().includeDecayedNature)
			chunk.setLayer(generator.streetLevel, Material.SAND);
		else
			chunk.setLayer(generator.streetLevel, generator.oreProvider.surfaceMaterial);
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {
		boolean decayed = buildingsDecay(generator);
		Gardens.drawYard(generator, platmap, chunk, this, generator.streetLevel + 1, decayed);
		generateSurface(generator, chunk, false);
	}

}
