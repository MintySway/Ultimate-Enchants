package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FarmlandBlock.class)
public abstract class FarmlandBlockMixin {

    // Lightweight: farmland is not trampled.
    @Inject(method = "turnToBaseBlock", at = @At("HEAD"), cancellable = true)
    private void ultimate_enchants_mod$lightweight(@Nullable Entity entity, BlockState state, Level level,
                                                   BlockPos pos, CallbackInfo ci) {
        if (EnchantHandlers.hasLightweight(entity)) {
            ci.cancel();
        }
    }
}
