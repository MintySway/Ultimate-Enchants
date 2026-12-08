package fi.MintySway.ultimate_enchants_mod.mixin;

import fi.MintySway.ultimate_enchants_mod.EnchantHandlers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TurtleEggBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TurtleEggBlock.class)
public abstract class TurtleEggBlockMixin {

    // Lightweight: turtle eggs are not stomped.
    @Inject(method = "canDestroyEgg", at = @At("HEAD"), cancellable = true)
    private void ultimate_enchants_mod$lightweight(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (EnchantHandlers.hasLightweight(entity)) {
            cir.setReturnValue(false);
        }
    }
}
