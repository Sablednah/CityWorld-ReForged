package me.daddychurchill.CityWorld.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * FABRIC: a block has changed, so a sign put up on it may have lost its wall (NeoForge: NeighborNotifyEvent), and a
 * level has been saved (NeoForge: LevelEvent.Save).
 */
@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {

    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void cityworld$signWall(BlockPos pos, BlockState old, BlockState now, int flags, CallbackInfo info) {
        me.daddychurchill.CityWorld.Support.SignTools.gone((ServerLevel) (Object) this, pos, now);
    }

    /** The record of which track each railway line was begun in is saved with the overworld (integration/TrackKits). */
    @Inject(method = "save", at = @At("TAIL"))
    private void cityworld$saved(net.minecraft.util.ProgressListener progress, boolean flush, boolean skip, CallbackInfo info) {
        if (!skip)
            me.daddychurchill.CityWorld.integration.TrackKits.save((ServerLevel) (Object) this);
    }
}
