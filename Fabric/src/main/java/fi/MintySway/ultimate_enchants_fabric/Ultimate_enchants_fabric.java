package fi.MintySway.ultimate_enchants_fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

public class Ultimate_enchants_fabric implements ModInitializer {

    @Override
    public void onInitialize() {
        ModConfig.load();

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
                EnchantHandlers.onBlockBreak(serverPlayer, serverLevel, pos, state, blockEntity);
            }
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel
                    && EnchantHandlers.onUseBlock(serverPlayer, serverLevel, hand, hit.getBlockPos())) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(EnchantHandlers::onServerTick);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                UeCommand.register(dispatcher));

        Constants.LOG.info("Ultimate Enchants loaded with {} enchantments.", ModEnchants.IDS.size());    }
}
