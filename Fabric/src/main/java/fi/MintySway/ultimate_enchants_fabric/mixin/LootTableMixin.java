package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.world.Container;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LootTable.class)
public abstract class LootTableMixin {

    // Structure loot: chests, barrels and chest minecarts that fill from a vanilla chests/ table may gain a custom book.
    @Inject(method = "fill", at = @At("RETURN"))
    private void ultimate_enchants_mod$addBook(Container container, LootParams params, long seed, CallbackInfo ci) {
        EnchantHandlers.endUnpack(container, params.getLevel());
    }
}
