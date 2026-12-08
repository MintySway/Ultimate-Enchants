package fi.MintySway.ultimateEnchants;

import org.bukkit.plugin.java.JavaPlugin;

public final class UltimateEnchants extends JavaPlugin {

    @Override
    public void onEnable() {
        // Load the default config before any enchant logic tries to read it.
        saveDefaultConfig();

        // One shared enchant registry is used across listeners, commands, and the tooltip hooks.
        CustomEnchantments enchants = new CustomEnchantments(this);
        getServer().getPluginManager().registerEvents(new EnchantListener(this, enchants), this);
        EnchantTooltipPackets.register(this, enchants);
        registerCommand("ue", new EnchantCommand(this, enchants));
    }

    @Override
    public void onDisable() {
    }
}
