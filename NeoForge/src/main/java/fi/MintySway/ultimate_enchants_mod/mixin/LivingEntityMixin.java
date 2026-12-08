package fi.MintySway.ultimate_enchants_mod.mixin;

import fi.MintySway.ultimate_enchants_mod.EnchantHandlers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    // Scavenger: mark the window in which this entity's loot may be redirected to the killer.
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void ultimate_enchants_mod$beginLoot(ServerLevel level, DamageSource source, CallbackInfo ci) {
        EnchantHandlers.beginDeathLoot((LivingEntity) (Object) this, source);
    }

    // Scavenger: a killed player's inventory is dropped through createItemStackToDrop instead of spawnAtLocation.
    @Inject(method = "createItemStackToDrop", at = @At("HEAD"), cancellable = true)
    private void ultimate_enchants_mod$scavenge(net.minecraft.world.item.ItemStack stack, boolean randomly, boolean thrownFromHand,
                                                org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.world.entity.item.ItemEntity> cir) {
        if (EnchantHandlers.captureDrop((LivingEntity) (Object) this, stack)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "dropAllDeathLoot", at = @At("RETURN"))
    private void ultimate_enchants_mod$endLoot(ServerLevel level, DamageSource source, CallbackInfo ci) {
        EnchantHandlers.endDeathLoot();
    }
}
