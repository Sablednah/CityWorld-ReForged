package me.daddychurchill.CityWorld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.mojang.serialization.Lifecycle;

import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;

import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;

/**
 * 1.20.1: a CityWorld world keeps its own dimensions over a datapack's.
 *
 * <p>{@code WorldDimensions.bake} takes each dimension from the datapacks' {@code dimension/} files FIRST and from the
 * world type only when no datapack has one. So a mod shipping {@code data/minecraft/dimension/overworld.json}
 * (Terralith for 1.20) made every new CityWorld world a vanilla one, with no error anywhere: measured 2026-12-15 on a
 * Fabric production server and on a real Forge 1.20.1 server with CityWorld 7.7.0 (generator NoiseBasedChunkGenerator
 * with Terralith, CityWorldChunkGenerator without it). The 1.21 lines keep CityWorld's world with the same mod.
 *
 * <p>So a dimension whose world-type generator is CityWorld's is taken from the world type: the datapack's copy of
 * that one key is left out. Any other world, and a realm switched back to vanilla in Customize (its generator is
 * vanilla's), still takes the datapack's, as vanilla means it to.
 */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsMixin {

    @ModifyVariable(method = "bake", at = @At("HEAD"), argsOnly = true)
    private Registry<LevelStem> cityworld$ownDimensions(Registry<LevelStem> datapack) {
        // The pack's own overworld, kept for CityWorld's biome reader whether or not this world takes it: Terralith for
        // 1.20 brings its biomes this way only (PresetBiomes.overworldOf)
        me.daddychurchill.CityWorld.worldgen.PresetBiomes.packDimension(datapack.get(LevelStem.OVERWORLD));
        Registry<LevelStem> own = ((WorldDimensions) (Object) this).dimensions();
        boolean any = false;
        for (var key : datapack.registryKeySet()) {
            LevelStem mine = own.get(key);
            if (mine != null && mine.generator() instanceof CityWorldChunkGenerator) {
                any = true;
                break;
            }
        }
        if (!any)
            return datapack;
        MappedRegistry<LevelStem> kept = new MappedRegistry<>(Registries.LEVEL_STEM, Lifecycle.stable());
        for (var entry : datapack.entrySet()) {
            LevelStem mine = own.get(entry.getKey());
            if (mine != null && mine.generator() instanceof CityWorldChunkGenerator) {
                me.daddychurchill.CityWorld.CityWorldMod.LOGGER.info(
                        "CityWorld: kept its own {} over a datapack's (a 1.20.1 datapack dimension otherwise replaces the world type's)",
                        entry.getKey().location());
                continue;
            }
            kept.register(entry.getKey(), entry.getValue(), datapack.lifecycle(entry.getValue()));
        }
        kept.freeze();
        return kept;
    }
}
