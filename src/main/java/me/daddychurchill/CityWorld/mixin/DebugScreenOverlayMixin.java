package me.daddychurchill.CityWorld.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import me.daddychurchill.CityWorld.client.CityWorldClient;

import net.minecraft.client.gui.components.DebugScreenOverlay;

/** FABRIC: CityWorld's lines at the foot of F3's left column (NeoForge's {@code CustomizeGuiOverlayEvent.DebugText}). */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {

    @Inject(method = "getGameInformation", at = @At("RETURN"))
    private void cityworld$debugLines(CallbackInfoReturnable<List<String>> cir) {
        CityWorldClient.debugLines(cir.getReturnValue());
    }
}
