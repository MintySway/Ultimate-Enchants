package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.TurtleEggBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TurtleEggBlock.class)
public abstract class TurtleEggBlockMixin {

    // Lightweight: turtle eggs are not stomped.
    @Inject(method = "canDestroyEgg", at = @At("HEAD"), cancellable = true)
    private void ultimate_enchants_mod$lightweight(ServerLevel level, BlockPos pos, Entity entity,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (EnchantHandlers.hasLightweight(entity)) {
            cir.setReturnValue(false);
        }
    }
}
