package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BigDripleafBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BigDripleafBlock.class)
public abstract class BigDripleafBlockMixin {

    // Lightweight: big dripleaf does not tilt.
    @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
    private void ultimate_enchants_mod$lightweight(BlockState state, Level level, BlockPos pos, Entity entity,
                                                   InsideBlockEffectApplier effectApplier, boolean isPrecise,
                                                   CallbackInfo ci) {
        if (EnchantHandlers.hasLightweight(entity)) {
            ci.cancel();
        }
    }
}
