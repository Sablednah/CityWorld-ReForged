package me.daddychurchill.CityWorld.Plats.Urban;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BiomeGrid;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.ConnectedLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.Colors;
import me.daddychurchill.CityWorld.Support.InitialBlocks;
import me.daddychurchill.CityWorld.Support.Odds;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;

public class GovernmentMonumentLot extends ConnectedLot {

	public GovernmentMonumentLot(PlatMap platmap, int chunkX, int chunkZ) {
		super(platmap, chunkX, chunkZ);

		botHeight = chunkOdds.calcRandomRange(2, 6);
		topHeight = chunkOdds.calcRandomRange(1, 3);
		monumentStyle = pickMonumentStyle();
		colors = new Colors(chunkOdds);
		loadMaterials(platmap);
	}

	private final int botHeight;
	private final int topHeight;
	private final int sectionHeight = 5;

	private Material foundationMaterial = Material.QUARTZ_BLOCK;
	private Material columnMaterial = Material.QUARTZ_BLOCK;
	private final Colors colors;

	private void loadMaterials(PlatMap platmap) {

		// what is it made of?
		foundationMaterial = platmap.generator.materialProvider.itemsSelectMaterial_GovernmentFoundations
				.getRandomMaterial(chunkOdds, foundationMaterial);
		columnMaterial = platmap.generator.materialProvider.itemsSelectMaterial_GovernmentWalls
				.getRandomMaterial(chunkOdds, columnMaterial);
	}

	private enum MonumentStyle {
		COLUMN, PYRAMID, PEDESTAL, CHICKEN
	}

	private final MonumentStyle monumentStyle;

	private MonumentStyle pickMonumentStyle() {
		MonumentStyle[] values = MonumentStyle.values();
		return values[chunkOdds.getRandomInt(values.length)];
	}

	@Override
	protected void generateActualChunk(CityWorldGenerator generator, PlatMap platmap, InitialBlocks chunk,
			BiomeGrid biomes, DataContext context, int platX, int platZ) {
		int sidewalkLevel = getSidewalkLevel(generator);
		Material sidewalkMaterial = getSidewalkMaterial();

		chunk.setLayer(sidewalkLevel - 3, 3, foundationMaterial);
		chunk.setLayer(sidewalkLevel, sidewalkMaterial);

		switch (monumentStyle) {
		case COLUMN:
			drawColumn(generator, chunk, sidewalkLevel, chunkOdds.playOdds(Odds.oddsPrettyLikely));
			break;
		case PYRAMID:
			drawPyramid(generator, chunk, sidewalkLevel, chunkOdds.getRandomInt(2, 4));
			break;
		case PEDESTAL:
			drawPedestal(generator, chunk, sidewalkLevel, chunkOdds.playOdds(Odds.oddsPrettyLikely));
			break;
		case CHICKEN:
			drawChicken(generator, chunk, sidewalkLevel, chunkOdds.playOdds(Odds.oddsPrettyLikely));
			break;
		}
	}

	private void drawColumn(CityWorldGenerator generator, InitialBlocks chunk, int y1, boolean doTop) {
		int y2 = y1 + botHeight * sectionHeight;
		int y3 = y2 + topHeight * sectionHeight;
		chunk.setBlocks(5, 11, y1, y2, 5, 11, columnMaterial);
		Material glass = colors.getGlass(); // (picked before the coin, as it always was)
		boolean core = chunkOdds.flipCoin();
		art(generator, chunk, () -> {
			chunk.setWalls(6, 10, y2, y3, 6, 10, glass);
			if (core)
				chunk.setBlocks(7, 9, y2, y3, 7, 9, columnMaterial);
			if (doTop) {
				chunk.setBlocks(7, 9, y3, 7, 9, columnMaterial);
			}
		});
	}

	private void drawChicken(CityWorldGenerator generator, InitialBlocks chunk, int y1, boolean doTop) {
		int y2 = y1 + botHeight * sectionHeight;
		chunk.setBlocks(6, 10, y1, y2, 5, 11, columnMaterial);
		chunk.setBlocks(5, 6, y1, y2, 6, 10, columnMaterial);
		chunk.setBlocks(10, 11, y1, y2, 6, 10, columnMaterial);
		chunk.setBlocks(4, 12, y2, 4, 12, columnMaterial);
		if (doTop) {
			if (chunkOdds.playOdds(Odds.oddsSomewhatUnlikely))
				art(generator, chunk, () -> generator.thingProvider.generateChicken(chunk, 1, y2 + 1, 4));
			else {
				int top = y2 + chunkOdds.calcRandomRange(3, 8);
				art(generator, chunk, () -> chunk.setBlocks(5, 11, y2 + 1, top, 5, 11, colors.getGlass()));
			}
		}
	}

	/**
	 * What stands on the monument's base (its glass, its figure), as a pack's block where a wrap file says so
	 * (worldgen/Wraps, target {@code art}); one roll a monument, by its chunk.
	 */
	private void art(CityWorldGenerator generator, InitialBlocks chunk, Runnable draw) {
		me.daddychurchill.CityWorld.worldgen.Wraps.draw(generator, me.daddychurchill.CityWorld.worldgen.Wraps.ART,
				me.daddychurchill.CityWorld.worldgen.Wraps.keyOf(chunk.getOriginX(), 0, chunk.getOriginZ()), draw);
	}

	private void drawPyramid(CityWorldGenerator generator, InitialBlocks chunk, int y, int scaleFactor) {
		chunk.setBlocks(2, 7, y, y + scaleFactor, 2, 7, columnMaterial);
		chunk.setBlocks(10, 15, y, y + scaleFactor, 2, 7, columnMaterial);
		chunk.setBlocks(2, 7, y, y + scaleFactor, 10, 15, columnMaterial);
		chunk.setBlocks(10, 15, y, y + scaleFactor, 10, 15, columnMaterial);

		for (int i = 1; i < 7; i++) {
			int xy1 = 2 + i;
			int xy2 = 15 - i;
			int y1 = y + i * scaleFactor;
			int y2 = y1 + (i == 6 ? 1 : scaleFactor);
			if (i < 6) {
				chunk.setWalls(xy1, xy2, y1, y2, xy1, xy2, columnMaterial);
				chunk.setWalls(xy1 + 1, xy2 - 1, y1, y2, xy1 + 1, xy2 - 1, columnMaterial);
			} else
				chunk.setBlocks(xy1, xy2, y1, y2, xy1, xy2, columnMaterial);
		}
	}

	/**
	 * A pedestal with a monument on it. Six wide, like the column: it was five, centred on cell 7, half a block off
	 * the middle of the chunk, for a statue five wide and one deep. The monuments are drawn for an even width.
	 */
	private void drawPedestal(CityWorldGenerator generator, InitialBlocks chunk, int y1, boolean doTop) {
		int y2 = y1 + botHeight * sectionHeight;
		int y3 = y2 + topHeight * sectionHeight;
		chunk.setBlocks(5, 11, y1, y2, 5, 11, columnMaterial);
		if (chunkOdds.flipCoin()) {

			// corner supports?
			chunk.setBlocks(5, y2, y3, 5, columnMaterial);
			chunk.setBlocks(5, y2, y3, 10, columnMaterial);

			chunk.setBlocks(10, y2, y3, 5, columnMaterial);
			chunk.setBlocks(10, y2, y3, 10, columnMaterial);

			int yT = y3;
			if (chunkOdds.flipCoin())
				yT = yT - sectionHeight;

			// side supports?
			if (chunkOdds.flipCoin()) {
				chunk.setBlocks(5, 6, y2, yT, 7, 9, columnMaterial);

				chunk.setBlocks(7, 9, y2, yT, 5, 6, columnMaterial);
				chunk.setBlocks(7, 9, y2, yT, 10, 11, columnMaterial);

				chunk.setBlocks(10, 11, y2, yT, 7, 9, columnMaterial);
			}

			// center bit?
			if (chunkOdds.flipCoin()) {
				if (chunkOdds.flipCoin())
					chunk.setBlocks(7, 9, y2, y3, 7, 9, columnMaterial);
				else
					chunk.setBlocks(6, 10, y2, yT, 6, 10, colors.getGlass());
			}

		} else {
			chunk.setBlocks(6, 10, y2, y3, 6, 10, colors.getGlass());
		}
		chunk.setBlocks(5, 11, y3, 5, 11, columnMaterial);
		if (doTop) {
			me.daddychurchill.CityWorld.Support.Monuments.Design design =
					me.daddychurchill.CityWorld.Support.Monuments.pick(chunkOdds);
			boolean turned = chunkOdds.flipCoin();
			Material stone = me.daddychurchill.CityWorld.Support.Monuments.pickStone(chunkOdds);
			art(generator, chunk, () -> me.daddychurchill.CityWorld.Support.Monuments.draw((a, y, c, material) -> {
				if (turned)
					chunk.setBlock(c, y, a, material);
				else
					chunk.setBlock(a, y, c, material);
			}, design, y3 + 1, stone, chunkOdds));
		} else {
			chunk.setBlocks(6, 10, y3 + 1, 6, 10, columnMaterial);
		}
	}

	@Override
	public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
		return new GovernmentMonumentLot(platmap, chunkX, chunkZ);
	}

	@Override
	protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
			DataContext context, int platX, int platZ) {
		// (until 8.2 a monument stood whole in the middle of any ruin)
		if (generator.flatWalls && buildingsDecay(generator)) {
			int foot = getSidewalkLevel(generator) + 1;
			destroyFreestanding(generator, chunk, foot,
					me.daddychurchill.CityWorld.Support.Wreck.topOf(chunk, foot, getTopY(generator, blockYs, 8, 8) + 24), false);
		}
	}

	@Override
	public int getBottomY(CityWorldGenerator generator) {
		return generator.streetLevel - sectionHeight;
	}

	@Override
	public int getTopY(CityWorldGenerator generator, AbstractCachedYs blockYs, int x, int z) {
		return generator.streetLevel + botHeight * sectionHeight + topHeight * sectionHeight;
	}

}
