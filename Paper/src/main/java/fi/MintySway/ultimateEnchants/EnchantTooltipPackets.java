package fi.MintySway.ultimateEnchants;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

public final class EnchantTooltipPackets {
    private EnchantTooltipPackets() {
    }

    // These packet hooks let us inject the extra lore text without mutating the actual enchant data.
    public static void register(Plugin plugin, CustomEnchantments enchants) {
        List<PacketType> packetTypes = new ArrayList<>(List.of(
                PacketType.Play.Server.SET_SLOT,
                PacketType.Play.Server.WINDOW_ITEMS
        ));
        addPacketType(packetTypes, plugin, "SET_PLAYER_INVENTORY");
        addPacketType(packetTypes, plugin, "SET_CURSOR_ITEM");
        addPacketType(packetTypes, plugin, "OPEN_WINDOW_MERCHANT");

        ProtocolLibrary.getProtocolManager().addPacketListener(new PacketAdapter(
                plugin,
                ListenerPriority.NORMAL,
                packetTypes.toArray(PacketType[]::new)
        ) {
            @Override
            public void onPacketSending(PacketEvent event) {
                Player player = event.getPlayer();
                if (player == null || event.isPlayerTemporary()) {
                    return;
                }

                PacketContainer packet = event.getPacket();
                PacketType type = packet.getType();
                if (type == PacketType.Play.Server.SET_SLOT
                        || isPacketType(type, "SET_PLAYER_INVENTORY")
                        || isPacketType(type, "SET_CURSOR_ITEM")) {
                    ItemStack item = packet.getItemModifier().readSafely(0);
                    if (item != null) {
                        packet.getItemModifier().write(0, enchants.addTooltipDescriptions(item));
                    }
                } else if (type == PacketType.Play.Server.WINDOW_ITEMS) {
                    List<ItemStack> items = packet.getItemListModifier().readSafely(0);
                    if (items != null && !items.isEmpty()) {
                        List<ItemStack> transformed = new ArrayList<>(items.size());
                        for (ItemStack item : items) {
                            transformed.add(item == null ? null : enchants.addTooltipDescriptions(item));
                        }
                        packet.getItemListModifier().write(0, transformed);
                    }
                } else if (isPacketType(type, "OPEN_WINDOW_MERCHANT")) {
                    List<MerchantRecipe> recipes = packet.getMerchantRecipeLists().readSafely(0);
                    if (recipes != null && !recipes.isEmpty()) {
                        List<MerchantRecipe> transformed = new ArrayList<>(recipes.size());
                        for (MerchantRecipe recipe : recipes) {
                            transformed.add(withTooltipResult(recipe, enchants));
                        }
                        packet.getMerchantRecipeLists().write(0, transformed);
                    }
                }
            }
        });
        plugin.getLogger().info("Registered ProtocolLib tooltip handling for inventory, cursor, and merchant packets.");
    }

    private static void addPacketType(List<PacketType> packetTypes, Plugin plugin, String fieldName) {
        try {
            PacketType packetType = (PacketType) PacketType.Play.Server.class.getField(fieldName).get(null);
            if (!packetTypes.contains(packetType)) {
                packetTypes.add(packetType);
            }
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("ProtocolLib does not expose the " + fieldName
                    + " inventory packet; install a build compatible with Minecraft 26.3 for complete tooltips.");
        }
    }

    private static boolean isPacketType(PacketType packetType, String fieldName) {
        try {
            return packetType == PacketType.Play.Server.class.getField(fieldName).get(null);
        } catch (ReflectiveOperationException exception) {
            return false;
        }
    }

    private static MerchantRecipe withTooltipResult(MerchantRecipe recipe, CustomEnchantments enchants) {
        MerchantRecipe transformed = new MerchantRecipe(
                enchants.addTooltipDescriptions(recipe.getResult()),
                recipe.getUses(),
                recipe.getMaxUses(),
                recipe.hasExperienceReward(),
                recipe.getVillagerExperience(),
                recipe.getPriceMultiplier(),
                recipe.getDemand(),
                recipe.getSpecialPrice()
        );
        transformed.setIngredients(recipe.getIngredients());
        return transformed;
    }
}
