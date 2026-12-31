package me.daddychurchill.CityWorld.Support;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.RoomFiles;

/**
 * The windows of a bathroom or a washroom are not seen through (8.2, in worlds made with it; setting
 * {@code treasures.interiors.bathrooms.frosted}; owner, 2026-12-29, of a shower forty floors up behind clear panes: "it
 * might be high up - but probably need a bit of privacy ... Might need a frosted glass - and glass pane").
 *
 * <p>The glass that is there is exchanged, a pane for a pane (joined as it was) and a block for a block: for a pack's
 * ({@code #cityworld:fittings/frosted_glass}, {@code frosted_glass_pane}: empty as shipped), else white stained glass. One
 * building has one kind. Bars and railings are no glass, and what is in those pools already stays.
 */
public final class FrostedGlass {

    private FrostedGlass() {
    }

    /** Frosts the windows in the walls {@code x1, x2, z1, z2} of a room, {@code height} blocks up from its floor. */
    public static void frost(CityWorldGenerator generator, RealBlocks chunk, int x1, int x2, int y, int z1, int z2, int height,
            long building) {
        if (!generator.flatWalls || !generator.getSettings().interiors.bathrooms().frosted())
            return;
        Odds one = new Odds(RoomFiles.mix(generator.getWorldSeed(), 0x66726F7374L, building));
        Material block = MaterialTags.pick(MaterialTags.FITTINGS_FROSTED_GLASS, one, Material.WHITE_STAINED_GLASS),
                pane = MaterialTags.pick(MaterialTags.FITTINGS_FROSTED_GLASS_PANE, one, Material.WHITE_STAINED_GLASS_PANE);
        for (int x = Math.max(0, x1); x <= Math.min(15, x2); x++)
            for (int z = Math.max(0, z1); z <= Math.min(15, z2); z++) {
                if ((x == x1 || x == x2) && (z == z1 || z == z2))
                    continue; // a corner of the walls: the next room's window may end in it
                for (int cy = y; cy < y + height; cy++) {
                    if (!chunk.isGlass(x, cy, z))
                        continue;
                    var cell = chunk.getActualBlock(x, cy, z);
                    BlockState was = cell.getBlockData();
                    boolean thin = was.getBlock() instanceof IronBarsBlock;
                    if (thin && !BuiltInRegistries.BLOCK.getKey(was.getBlock()).getPath().contains("glass")
                            || was.is(MaterialTags.FITTINGS_FROSTED_GLASS) || was.is(MaterialTags.FITTINGS_FROSTED_GLASS_PANE))
                        continue;
                    cell.setBlockData((thin ? pane : block).getBlockState().getBlock().withPropertiesOf(was));
                }
            }
    }
}
