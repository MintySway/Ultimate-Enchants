package fi.MintySway.ultimateEnchants;

import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.data.EnchantmentRegistryEntry;
import io.papermc.paper.registry.event.RegistryEvents;
import io.papermc.paper.registry.set.RegistryKeySet;
import io.papermc.paper.registry.set.RegistrySet;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemType;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.Locale;

public final class EnchantBootstrap implements PluginBootstrap {
    @Override
    public void bootstrap(BootstrapContext context) {
        // Register the custom enchantments with Paper's registry before the server starts accepting item interactions.
        context.getLifecycleManager().registerEventHandler(RegistryEvents.ENCHANTMENT.compose(), event -> {
            for (CustomEnchantments.Definition enchant : CustomEnchantments.definitions()) {
                TypedKey<org.bukkit.enchantments.Enchantment> key = TypedKey.create(
                        RegistryKey.ENCHANTMENT, "ultimateenchants:" + enchant.id()
                );
                event.registry().register(key, builder -> configure(builder, enchant));
            }
        });
    }

    private void configure(
            EnchantmentRegistryEntry.Builder builder,
            CustomEnchantments.Definition enchant
    ) {
        RegistryKeySet<ItemType> supportedItems = RegistrySet.keySet(
                RegistryKey.ITEM,
                enchant.supportedItems().stream()
                        .map(material -> TypedKey.create(
                                RegistryKey.ITEM,
                                NamespacedKey.minecraft(material.toLowerCase(Locale.ROOT))
                        ))
                        .toList()
        );
        builder.description(Component.text(enchant.name()))
                .supportedItems(supportedItems)
                .primaryItems(supportedItems)
                // The enchantments are added by independent chance rolls, not the weighted table pool.
                .weight(1)
                .maxLevel(enchant.maxLevel())
                .minimumCost(EnchantmentRegistryEntry.EnchantmentCost.of(1, 1))
                .maximumCost(EnchantmentRegistryEntry.EnchantmentCost.of(50, 10))
                .anvilCost(1)
                .activeSlots(EquipmentSlotGroup.ANY);
    }
}
