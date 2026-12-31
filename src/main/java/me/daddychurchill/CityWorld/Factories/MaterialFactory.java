package me.daddychurchill.CityWorld.Factories;

import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.compat.BlockFace;

import me.daddychurchill.CityWorld.Support.AbstractBlocks;
import me.daddychurchill.CityWorld.Support.Odds;

public abstract class MaterialFactory {

	public enum VerticalStyle {
		GGGG, WGGG, WGGW, WWWW
	}

	public enum HorizontalStyle {
		WG, WGG, WGGG, WWG, WWGG, GGGG, RANDOM
	}

	private final VerticalStyle verticalStyle;
	public final HorizontalStyle horizontalStyle;
	private final Boolean decayed;
	final Odds odds;

	/**
	 * Set in a world made with 8.2 or later: what is chosen a cell at a time (the RANDOM rhythm's glass or wall, a
	 * decayed window's missing pane) comes from the cell's place and not from {@link #odds}. A building's chunks
	 * share ONE of these with the first chunk's own dice in it, and they are drawn on different threads: the same
	 * seed gave the same factory other windows from run to run, and moved every later throw of the first chunk's.
	 */
	private Long placeSeed;

	private static final double oddsOfDecay = Odds.oddsSomewhatLikely;

	MaterialFactory(Odds odds, boolean decayed) {
		super();
		this.odds = odds;
		this.decayed = decayed;
		verticalStyle = pickVerticalStyle();
		horizontalStyle = pickHorizontalStyle();
	}

	/** A wall whose rhythm is given, not rolled (a building kind's {@code walls.across} and {@code walls.up}); null rolls. */
	MaterialFactory(Odds odds, boolean decayed, VerticalStyle up, HorizontalStyle across) {
		super();
		this.odds = odds;
		this.decayed = decayed;
		verticalStyle = up != null ? up : pickVerticalStyle();
		horizontalStyle = across != null ? across : pickHorizontalStyle();
	}

	MaterialFactory(MaterialFactory other) {
		super();
		odds = other.odds;
		decayed = other.decayed;
		verticalStyle = other.verticalStyle;
		horizontalStyle = other.horizontalStyle;
		placeSeed = other.placeSeed;
	}

	/** Chooses by place from here on ({@link #placeSeed}); before any copy of this one is made. */
	public MaterialFactory byPlace(long worldSeed) {
		placeSeed = worldSeed;
		return this;
	}

	private long place(AbstractBlocks blocks, int x, int y, int z, long salt) {
		return me.daddychurchill.CityWorld.worldgen.RoomFiles.mix(placeSeed, salt, blocks.getBlockX(x), y, blocks.getBlockZ(z));
	}

	public boolean isSame(MaterialFactory other) {
		return verticalStyle == other.verticalStyle && horizontalStyle == other.horizontalStyle;
	}

	VerticalStyle pickVerticalStyle() {
		switch (odds.getRandomInt(3)) {
		default:
			return VerticalStyle.GGGG;
		case 1:
			return VerticalStyle.WGGW;
		case 2:
			return VerticalStyle.WGGG;
//		case 3:
//			return VerticalStyle.WWWW;
		}
	}

	HorizontalStyle pickHorizontalStyle() {
		switch (odds.getRandomInt(7)) {
		default:
			return HorizontalStyle.RANDOM;
		case 1:
			return HorizontalStyle.WG;
		case 2:
			return HorizontalStyle.WGG;
		case 3:
			return HorizontalStyle.WGGG;
		case 4:
			return HorizontalStyle.WWG;
		case 5:
			return HorizontalStyle.WWGG;
		case 6:
			return HorizontalStyle.GGGG;
		}
	}

	Material pickMaterial(AbstractBlocks blocks, int x, int y, int z, Material primary, Material secondary, int i) {
		switch (horizontalStyle) {
		case WG:
			return i % 2 == 0 ? primary : secondary;
		case WGG:
			return i % 3 == 0 ? primary : secondary;
		case WGGG:
			return i % 4 == 0 ? primary : secondary;
		case WWG:
			return ((i % 3 == 0) || (i % 3 == 1)) ? primary : secondary;
		case WWGG:
			return ((i % 4 == 0) || (i % 4 == 1)) ? primary : secondary;
		case GGGG:
			return secondary;
		default: // case RANDOM:
			if (placeSeed != null)
				return (place(blocks, x, y, z, 0x70616E65L) >>> 63) == 0 ? primary : secondary;
			return odds.flipCoin() ? primary : secondary;
		}
	}

	private void decayMaterial(AbstractBlocks blocks, int x, int y1, int y2, int z) {
		if (placeSeed != null) {
			if (!decayed)
				return;
			long h = place(blocks, x, y1, z, 0x6465636179L);
			if ((h >>> 40) / (double) (1 << 24) < oddsOfDecay)
				blocks.clearBlock(x, y1 + (int) ((h & 0xFFFFFF) % Math.max(1, y2 - y1)), z);
			return;
		}
		if (decayed && odds.playOdds(oddsOfDecay)) {
			int range = Math.max(1, y2 - y1);
			blocks.clearBlock(x, y1 + odds.getRandomInt(range), z);
		}
	}

	public abstract void placeMaterial(AbstractBlocks blocks, Material primary, Material secondary, int x, int y1,
			int y2, int z, BlockFace... facing);

	void placeMaterial(AbstractBlocks blocks, Material primary, Material secondary, Material glass, int x,
			int y1, int y2, int z, BlockFace... facing) {
		switch (verticalStyle) {
		case WGGG:
			blocks.setBlocks(x, y1, y1 + 1, z, primary);
			blocks.setBlocks(x, y1 + 1, y2, z, glass, facing);
			if (glass == secondary)
				decayMaterial(blocks, x, y1 + 1, y2, z);
			break;
		case WGGW:
			blocks.setBlocks(x, y1, y1 + 1, z, primary);
			blocks.setBlocks(x, y1 + 1, y2 - 1, z, glass, facing);
			blocks.setBlocks(x, y2 - 1, y2, z, primary);
			if (glass == secondary)
				decayMaterial(blocks, x, y1 + 1, y2 - 1, z);
			break;
		case GGGG:
			blocks.setBlocks(x, y1, y2, z, glass, facing);
			if (glass == secondary)
				decayMaterial(blocks, x, y1, y2, z);
			break;
		case WWWW:
			blocks.setBlocks(x, y1, y2, z, primary);
			break;
		}
	}
}
