package me.daddychurchill.CityWorld.Plats.Nature;

import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.ConstructLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plugins.StructureInAirProvider;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;

public class HotairBalloonLot extends ConstructLot {

	public HotairBalloonLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);
		trulyIsolated = true;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new HotairBalloonLot(platmap, chunkX, chunkZ);
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return blockYs.getMaxHeight() + 20;
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {
		// TODO what?
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {

		// place snow
		generateSurface(generator, chunk, false);

		// where is the surface?
		int atY = getBottomY(generator);

		// a pack's own in its place (worldgen/Airborne, 7.4): an aerostat on its tether
		var craft = me.daddychurchill.CityWorld.worldgen.Airborne.pick(generator,
				me.daddychurchill.CityWorld.worldgen.Airborne.BALLOON, chunk.sectionX, chunk.sectionZ);
		if (craft != null && me.daddychurchill.CityWorld.worldgen.Airborne.place(chunk, craft, blockYs.getBlockY(8, 8),
				chunkOdds)) {
			generator.reportLocation("balloon", craft.title().orElse("Hot Air Balloon"), chunk);
			return;
		}

		// hot air balloon
		generator.reportLocation("balloon", "Hot Air Balloon", chunk);
		int rangeY = Math.max(2, chunk.height - StructureInAirProvider.hotairBalloonHeight - atY);
		generator.structureInAirProvider.generateHotairBalloon(generator, chunk, context,
				atY + chunkOdds.getRandomInt(rangeY), chunkOdds);
	}
}
