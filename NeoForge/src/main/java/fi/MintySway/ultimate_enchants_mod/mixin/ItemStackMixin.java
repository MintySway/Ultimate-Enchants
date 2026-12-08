package fi.MintySway.ultimate_enchants_mod.mixin;

import fi.MintySway.ultimate_enchants_mod.EnchantHandlers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    // Restore: absorb the hit that would break the item. Every damage path (including the ServerPlayer overload)
    // ends up in this LivingEntity overload.
    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), cancellable = true)
    private void ultimate_enchants_mod$restore(int damage, ServerLevel level, @Nullable LivingEntity owner,
                                               Consumer<ItemStack> onBreak, CallbackInfo ci) {
        if (EnchantHandlers.tryRestore(level, (ItemStack) (Object) this, damage)) {
            ci.cancel();
        }
    }
}
