package fi.MintySway.ultimate_enchants_fabric.mixin;

import fi.MintySway.ultimate_enchants_fabric.EnchantHandlers;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    // Soulbound: the respawned player inherits Soulbound items from the dead one.
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void ultimate_enchants_mod$copySoulbound(ServerPlayer old, boolean keepEverything, CallbackInfo ci) {
        EnchantHandlers.copySoulbound(old, (ServerPlayer) (Object) this);
    }
}
