package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.FinishedBuildingLot;
import me.daddychurchill.CityWorld.Support.PlatMap;

public abstract class IndustrialBuildingLot extends FinishedBuildingLot {

	@Override
	protected boolean stripLit() {
		return true;
	}


	@Override
	public me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation defaultLoot() {
		return me.daddychurchill.CityWorld.Plugins.LootProvider.LootLocation.WAREHOUSE;
	}

	IndustrialBuildingLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);

		height = 1;
		depth = 0;
		roofStyle = chunkOdds.flipCoin() ? RoofStyle.EDGED : RoofStyle.FLATTOP;
		roofFeature = roofFeature == RoofFeature.ANTENNAS ? RoofFeature.CONDITIONERS : roofFeature;
		insetStyle = InsetStyle.STRAIGHT;
		rounded = false;
	}

	/** Half the time an industrial building's street door is a garage door, where a mod supplies one. */
	@Override
	protected net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> garageDoorPool() {
		return chunkOdds.flipCoin() ? me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_GARAGE_DOOR : null;
	}

	/** Factories and warehouses open onto the street through metal doors, where a mod supplies them. */
	@Override
	protected net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> exteriorDoorPool() {
		return me.daddychurchill.CityWorld.Support.MaterialTags.FITTINGS_INDUSTRIAL_DOOR;
	}

	@Override
	protected void calculateOptions(DataContext context) {
		super.calculateOptions(context);

		// how do the walls inset?
		insetWallWE = 1;
		insetWallNS = 1;

		// what about the ceiling?
		insetCeilingWE = insetWallWE;
		insetCeilingNS = insetWallNS;

		// nudge in a bit more as we go up
		insetInsetMidAt = 1;
		insetInsetHighAt = 1;
		insetStyle = InsetStyle.STRAIGHT;
	}

}
