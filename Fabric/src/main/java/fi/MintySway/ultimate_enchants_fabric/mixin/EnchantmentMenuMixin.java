package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {
    @Shadow
    @Final
    private Container enchantSlots;

    // Enchanting table: independent chance rolls for each custom enchantment on top of the vanilla result.
    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void ultimate_enchants_mod$rollCustomEnchants(Player player, int id, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && player instanceof ServerPlayer serverPlayer) {
            EnchantHandlers.onTableEnchant(serverPlayer, this.enchantSlots.getItem(0), id);
            this.enchantSlots.setChanged();
        }
    }
}
