package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow
    @Final
    public Player player;

    // Soulbound: set these items aside while everything else drops, then put them back in their slots.
    @Inject(method = "dropAll", at = @At("HEAD"))
    private void ultimate_enchants_mod$holdSoulbound(CallbackInfo ci) {
        EnchantHandlers.holdSoulbound(this.player);
    }

    @Inject(method = "dropAll", at = @At("RETURN"))
    private void ultimate_enchants_mod$releaseSoulbound(CallbackInfo ci) {
        EnchantHandlers.releaseSoulbound(this.player);
    }
}
