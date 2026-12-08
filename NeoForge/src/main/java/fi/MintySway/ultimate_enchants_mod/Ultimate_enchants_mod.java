package fi.MintySway.ultimate_enchants_mod;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(Constants.MOD_ID)
public class Ultimate_enchants_mod {

    public Ultimate_enchants_mod(IEventBus eventBus) {
        // Game events are registered through @EventBusSubscriber on NeoForgeEvents / NeoForgeClientEvents.
        CommonClass.init();
    }
}
