package me.daddychurchill.CityWorld.mixin;

import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import me.daddychurchill.CityWorld.client.CityWorldClient;

import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.resources.Identifier;

/**
 * FABRIC: CityWorld's F3 entry shown in the overlay under the default profile, as NeoForge's
 * {@code RegisterDebugEntriesEvent.includeInProfile(id, DEFAULT, IN_OVERLAY)} does on the other lines. Vanilla's
 * profile table is fixed at class load, so the entry is added where the default profile is applied; a player's own
 * choice for it (saved, or a profile without it) is left alone.
 */
@Mixin(DebugScreenEntryList.class)
public abstract class DebugScreenEntryListMixin {

    @Shadow
    private Map<Identifier, DebugScreenEntryStatus> allStatuses;

    // 26.x has no loadDefaultProfile (1.21.11's): load() with no saved file, a file it cannot read, or a saved
    // profile, and loadProfile(profile) all apply a profile here
    @Inject(method = "resetToProfile", at = @At("TAIL"))
    private void cityworld$profile(DebugScreenProfile profile, CallbackInfo ci) {
        if (profile == DebugScreenProfile.DEFAULT)
            allStatuses.putIfAbsent(CityWorldClient.DEBUG_ENTRY, DebugScreenEntryStatus.IN_OVERLAY);
    }
}
