package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ReloadableServerRegistries.Holder.class)
public abstract class ReloadableRegistriesHolderMixin {

    // Structure loot: loot tables carry no id, so remember which one a container just asked for.
    @Inject(method = "getLootTable", at = @At("HEAD"))
    private void ultimate_enchants_mod$rememberTable(ResourceKey<LootTable> key, CallbackInfoReturnable<LootTable> cir) {
        EnchantHandlers.beginUnpack(key);
    }
}
