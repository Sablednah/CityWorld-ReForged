package me.daddychurchill.CityWorld.Plats.Urban;

import java.util.List;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.Palettes;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.Support.RealBlocks;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import me.daddychurchill.CityWorld.worldgen.BuildingCatalog;

/**
 * An open square from a building kind of {@code "type": "cityworld:square"} (7.4): a lot beside a road, paved at
 * the pavement's level from edge to edge, with nothing built on it. What stands there is a pack's: a spawn file's
 * {@code market} spots are its two rows of cells facing each other across the square (as on a market street), so
 * the files that dress a market street dress a market square, every one of them, and {@code outdoors} and
 * {@code sidewalk}-free files may name the kind in {@code lots}. The paving is the kind's {@code palette.floor},
 * else the world's {@code street/pedestrian}, else the pavement's own.
 */
public class SquareLot extends ConcreteLot {

    private final BuildingCatalog.Entry entry;
    private final BlockFace front;

    public SquareLot(PlatMap platmap, int chunkX, int chunkZ, BuildingCatalog.Entry entry, BlockFace front) {
        super(platmap, chunkX, chunkZ);
        this.entry = entry;
        this.front = front;
        trulyIsolated = false; // it is where it was put: never swapped for a backfill lot
    }

    public BuildingCatalog.Entry entry() {
        return entry;
    }

    /** The side its road is on. */
    public BlockFace front() {
        return front;
    }

    @Override
    public PlatLot newLike(PlatMap platmap, int chunkX, int chunkZ) {
        return new SquareLot(platmap, chunkX, chunkZ, entry, front);
    }

    @Override
    public PlatLot validateLot(PlatMap platmap, int platX, int platZ) {
        return null;
    }

    @Override
    public boolean floodsNeighbours() {
        return false;
    }

    @Override
    protected void generateActualBlocks(CityWorldGenerator generator, PlatMap platmap, RealBlocks chunk,
            DataContext context, int platX, int platZ) {
        int level = getSidewalkLevel(generator);
        Material paving = Palettes.pickWorld(generator, Palettes.Part.STREET_PEDESTRIAN, getSidewalkMaterial());
        List<Material> own = DataBuildingLot.pool(entry.kind().palette().getOrDefault("floor", List.of()));
        if (!own.isEmpty())
            paving = own.get(Math.floorMod(entry.id().hashCode(), own.size()));
        chunk.setLayer(level - 3, 3, generator.materialProvider.itemsSelectMaterial_BuildingCeilings.getRandomMaterial(chunkOdds));
        boolean slab = paving.getBlockState()
                .hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE);
        if (slab) // a slab pavement is laid whole here: stalls and their customers stand on it
            chunk.setBlocks(0, 16, level, 0, 16, paving, net.minecraft.world.level.block.state.properties.SlabType.DOUBLE);
        else
            chunk.setLayer(level, paving);
        generator.reportLocation(entry.path(), entry.kind().title(), chunk);
    }
}
