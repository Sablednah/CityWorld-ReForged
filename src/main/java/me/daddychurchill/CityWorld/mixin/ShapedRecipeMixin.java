package me.daddychurchill.CityWorld.mixin;

import com.google.gson.JsonObject;
import me.daddychurchill.CityWorld.Support.SignTools;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * (8.2) A recipe file names an item and a count on 1.20.1 and nothing else: the building sign is a sheet of paper with its
 * name and its mark in the item's data. The result of {@code cityworld:building_sign} carries the key
 * {@code cityworld_sign}, and becomes that item here; no other recipe is looked at. The recipe stays the game's own
 * shaped one, so a player without the mod is sent it like any other.
 */
@Mixin(ShapedRecipe.class)
public abstract class ShapedRecipeMixin {
    @Inject(method = "itemStackFromJson", at = @At("RETURN"), cancellable = true)
    private static void cityworld$buildingSign(JsonObject json, CallbackInfoReturnable<ItemStack> cir) {
        if (json.has("cityworld_sign"))
            cir.setReturnValue(SignTools.item(null));
    }
}
