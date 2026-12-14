package me.daddychurchill.CityWorld.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import me.daddychurchill.CityWorld.client.PresetEditors;

import net.minecraft.client.gui.screens.worldselection.PresetEditor;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

/** FABRIC: the create-world screen's Customize button for CityWorld's world types (see {@link PresetEditors}). */
@Mixin(WorldCreationUiState.class)
public abstract class WorldCreationUiStateMixin {

    @Shadow
    public abstract WorldCreationUiState.WorldTypeEntry getWorldType();

    @Inject(method = "getPresetEditor", at = @At("HEAD"), cancellable = true)
    private void cityworld$presetEditor(CallbackInfoReturnable<PresetEditor> cir) {
        var preset = getWorldType().preset();
        if (preset == null)
            return;
        PresetEditor ours = PresetEditors.get(preset.unwrapKey());
        if (ours != null)
            cir.setReturnValue(ours);
    }
}
