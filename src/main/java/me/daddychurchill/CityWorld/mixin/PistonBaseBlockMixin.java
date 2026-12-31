package me.daddychurchill.CityWorld.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FABRIC: a piston has moved blocks, and a sign's wall may have been among them (NeoForge: PistonEvent.Post). */
@Mixin(PistonBaseBlock.class)
abstract class PistonBaseBlockMixin {

    /** @param kind what the piston did: 0 pushed, anything else drew back */
    @Inject(method = "triggerEvent", at = @At("RETURN"))
    private void cityworld$signWall(BlockState state, Level level, BlockPos pos, int kind, int facing,
            CallbackInfoReturnable<Boolean> info) {
        if (!info.getReturnValueZ() || !(level instanceof ServerLevel server))
            return;
        Direction way = state.getValue(DirectionalBlock.FACING);
        me.daddychurchill.CityWorld.Support.SignTools.moved(server, pos, kind == 0 ? way : way.getOpposite());
    }
}
