package me.daddychurchill.CityWorld.Plats.Rural;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.IsolatedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;

public class HouseLot extends IsolatedLot {

	public HouseLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);

		style = LotStyle.STRUCTURE;
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new HouseLot(platmap, chunkX, chunkZ);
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
		// make room
		chunk.airoutLayer(generator, generator.streetLevel + 1, DataContext.FloorHeight * 2, 2, true);

		// ground please
		if (generator.getSettings().includeDecayedNature)
			chunk.setLayer(generator.streetLevel, Material.SAND);
		else
			chunk.setLayer(generator.streetLevel, generator.oreProvider.surfaceMaterial);
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {
		// now make a house
		int atY = generator.streetLevel + 1;
		me.daddychurchill.CityWorld.Support.CornerShop shop = shopDownstairs(generator, platmap, platX, platZ);
		int floors = shop == null
				? generator.structureOnGroundProvider.generateHouse(generator, chunk, context, chunkOdds, atY, 2)
				: generator.structureOnGroundProvider.generateHouse(generator, chunk, context, chunkOdds, atY, 2,
						me.daddychurchill.CityWorld.Plugins.StructureOnGroundProvider.MaxSize, shop);

		// its garden (8.2): a fence or a hedge, a gate and a path to the door, a mailbox by the gate. Only for a
		// plain house (a flooded or a buried one, a corner shop: none), and no dice of the lot are thrown
		if (getClass() == HouseLot.class && me.daddychurchill.CityWorld.Support.Gardens.enabled(generator))
			me.daddychurchill.CityWorld.Support.Gardens.drawHouse(generator, platmap, chunk, this, atY,
					buildingsDecay(generator));

		// not a happy place?
		if (buildingsDecay(generator))
			destroyBuilding(generator, atY, floors);
		else
			generateSurface(generator, chunk, false);
		generator.spawnProvider.spawnFamily(generator, chunk, chunkOdds, shop == null ? 5 : shop.homeX,
				shop == null || shop.homeY == 0 ? atY : shop.homeY, shop == null ? 5 : shop.homeZ);
	}

	/** (8.2) What makes the ground floor of this house a shop; null for a house. */
	protected me.daddychurchill.CityWorld.Support.CornerShop shopDownstairs(CityWorldGenerator generator, PlatMap platmap,
			int platX, int platZ) {
		return null;
	}

}
