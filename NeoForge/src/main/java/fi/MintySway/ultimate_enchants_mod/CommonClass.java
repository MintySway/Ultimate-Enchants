package fi.MintySway.ultimate_enchants_mod;

// This class is part of the common project meaning it is shared between all supported loaders. Loader entry points
// call init() and then forward their own events to EnchantHandlers.
public class CommonClass {

    public static void init() {
        ModConfig.load();
        Constants.LOG.info("Ultimate Enchants loaded with {} enchantments.", ModEnchants.IDS.size());
    }
}
