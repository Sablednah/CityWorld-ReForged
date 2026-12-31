package me.daddychurchill.CityWorld.Factories;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BlockFace;

import me.daddychurchill.CityWorld.Support.AbstractBlocks;
import me.daddychurchill.CityWorld.Support.Odds;

public class OutsideWEWallFactory extends MaterialFactory {

	public OutsideWEWallFactory(Odds odds, boolean decayed) {
		super(odds, decayed);
	}

	public OutsideWEWallFactory(Odds odds, boolean decayed, VerticalStyle up, HorizontalStyle across) {
		super(odds, decayed, up, across);
	}

	public OutsideWEWallFactory(MaterialFactory other) {
		super(other);
	}

	@Override
	public void placeMaterial(AbstractBlocks blocks, Material primary, Material secondary, int x, int y1, int y2, int z,
			BlockFace... facing) {
		super.placeMaterial(blocks, primary, secondary, pickMaterial(blocks, x, y1, z, primary, secondary, x), x, y1, y2, z, facing);
	}
}
