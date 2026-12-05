package me.daddychurchill.CityWorld.Plats.Nature;

import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.ConstructLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;

public final class FlyingSaucerLot extends ConstructLot {

	public FlyingSaucerLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		// TODO Auto-generated constructor stub
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new FlyingSaucerLot(platmap, chunkX, chunkZ);
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {
		// TODO Auto-generated method stub

	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {

		// place snow
		generateSurface(generator, chunk, false);

		// a pack's own in its place (worldgen/Airborne, 7.4)
		var craft = me.daddychurchill.CityWorld.worldgen.Airborne.pick(generator,
				me.daddychurchill.CityWorld.worldgen.Airborne.SAUCER, chunk.sectionX, chunk.sectionZ);
		if (craft != null && me.daddychurchill.CityWorld.worldgen.Airborne.place(chunk, craft, blockYs.getBlockY(8, 8),
				chunkOdds)) {
			generator.reportLocation("saucer", craft.title().orElse("Flying Saucer"), chunk);
			return;
		}

		// saucer?
		generator.reportLocation("saucer", "Flying Saucer", chunk);
		generator.structureInAirProvider.generateSaucer(generator, chunk,
				(chunk.height - 32) + chunkOdds.getRandomInt(16), false);
	}

}
