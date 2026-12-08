package fi.MintySway.ultimate_enchants_mod.mixin;

import fi.MintySway.ultimate_enchants_mod.EnchantHandlers;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    // Slot 2 is the anvil's result slot.
    private static final int ULTIMATE_ENCHANTS_MOD$RESULT_SLOT = 2;

    // Vanilla lets creative players put any enchantment on any item. Custom enchantments stay on their own item types.
    @Inject(method = "createResult", at = @At("TAIL"))
    private void ultimate_enchants_mod$rejectMisplaced(CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        ItemStack result = menu.getSlot(ULTIMATE_ENCHANTS_MOD$RESULT_SLOT).getItem();
        if (EnchantHandlers.hasMisplacedEnchant(result)) {
            menu.getSlot(ULTIMATE_ENCHANTS_MOD$RESULT_SLOT).set(ItemStack.EMPTY);
        }
    }
}
