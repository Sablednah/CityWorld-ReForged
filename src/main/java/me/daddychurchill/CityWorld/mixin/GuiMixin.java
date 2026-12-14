package me.daddychurchill.CityWorld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import me.daddychurchill.CityWorld.client.ExperimentalWarningSkip;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;

/**
 * FABRIC: a screen about to open, which NeoForge's {@code ScreenEvent.Opening} gives (see {@link ExperimentalWarningSkip}).
 * 26.2 moved the open screen and {@code setScreen} from {@code Minecraft} to {@code Gui}.
 */
@Mixin(Gui.class)
public abstract class GuiMixin {

    @Shadow
    private Screen screen;

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void cityworld$opening(Screen next, CallbackInfo ci) {
        if (ExperimentalWarningSkip.skip(this.screen, next))
            ci.cancel();
    }
}
