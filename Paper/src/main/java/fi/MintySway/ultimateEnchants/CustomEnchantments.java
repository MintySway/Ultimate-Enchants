package fi.MintySway.ultimateEnchants;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.List;

public final class CustomEnchantments {
    // The definition list is the source of truth for IDs, display names, max level, and supported item types.
    private static final List<Definition> DEFINITIONS = List.of(
            definition("excavator", "Excavator", 1, "Mines blocks in a 3x3 pattern.", "PICKAXE_SHOVEL"),
            definition("soulbound", "Soulbound", 1, "Protects from being dropped on death.", "DURABLE"),
            definition("wisdom", "Wisdom", 5, "Mobs drops x%modifier% more XP.", "WEAPON"),
            definition("scavenger", "Scavenger", 1, "Moves all entity's loot directly to your inventory.", "WEAPON"),
            definition("restore", "Restore", 3, "%chance% chance to save item from breaking back to %amount%", "DURABLE"),
            definition("speed", "Speed", 2, "Grants permanent Speed effect.", "BOOTS"),
            definition("water_breathing", "Water Breathing", 1, "Grants permanent Water Breathing effect.", "HELMET"),
            definition("lightweight", "Lightweight", 1, "You can safely jump on turtle eggs, farmlands and big dripleaf.", "BOOTS"),
            definition("haste", "Haste", 3, "Grants Haste effect when mining blocks.", "TOOLS"),
            definition("replanter", "Replanter", 1, "Automatically replant crops on right click and when harvest.", "HOE")
    );

    private final UltimateEnchants plugin;
    private final Map<String, Enchant> enchants = new LinkedHashMap<>();

    public CustomEnchantments(UltimateEnchants plugin) {
        this.plugin = plugin;
        // Build the runtime enchant map once so lookups stay cheap during item checks and command use.
        for (Definition definition : DEFINITIONS) {
            enchants.put(definition.id(), new Enchant(
                    definition.id(),
                    definition.name(),
                    definition.maxLevel(),
                    new NamespacedKey(plugin, "enchant_" + definition.id()),
                    new NamespacedKey(plugin, definition.id())
            ));
        }
    }

    public static List<Definition> definitions() {
        return DEFINITIONS;
    }

    private static Definition definition(String id, String name, int maxLevel, String tooltip, String itemSet) {
        return new Definition(id, name, maxLevel, java.util.Arrays.stream(Material.values())
                .map(Enum::name)
                .filter(material -> !material.startsWith("LEGACY_") && supported(itemSet, material))
                .toList(), tooltip);
    }

    private static boolean supported(String itemSet, String type) {
        return switch (itemSet) {
            case "PICKAXE" -> type.endsWith("_PICKAXE");
            case "PICKAXE_SHOVEL" -> type.endsWith("_PICKAXE") || type.endsWith("_SHOVEL");
            case "DURABLE" -> isDurableItem(type);
            case "WEAPON" -> type.endsWith("_SWORD") || type.endsWith("_AXE");
            case "ARMOR" -> isArmor(type);
            case "HELMET" -> type.endsWith("_HELMET");
            case "BOOTS" -> type.endsWith("_BOOTS");
            case "TOOLS" -> type.endsWith("_PICKAXE") || type.endsWith("_SHOVEL")
                    || type.endsWith("_AXE") || type.endsWith("_HOE");
            case "HOE" -> type.endsWith("_HOE");
            default -> false;
        };
    }

    private static boolean isDurableItem(String type) {
        return !type.startsWith("LEGACY_") && (isArmor(type) || type.endsWith("_SWORD") || type.endsWith("_AXE")
                || type.endsWith("_PICKAXE") || type.endsWith("_SHOVEL") || type.endsWith("_HOE")
                || switch (type) {
                    case "BOW", "CROSSBOW", "TRIDENT", "ELYTRA", "FISHING_ROD", "SHEARS",
                            "FLINT_AND_STEEL", "SHIELD", "BRUSH", "MACE", "SPEAR",
                            "CARROT_ON_A_STICK", "WARPED_FUNGUS_ON_A_STICK" -> true;
                    default -> false;
                });
    }

    private static boolean isArmor(String type) {
        return type.endsWith("_HELMET") || type.endsWith("_CHESTPLATE")
                || type.endsWith("_LEGGINGS") || type.endsWith("_BOOTS");
    }

    public Enchant get(String id) {
        if (id == null) {
            return null;
        }
        String normalized = id.toLowerCase(Locale.ROOT).replace(' ', '_');
        Enchant enchant = enchants.get(normalized);
        if (enchant != null) {
            return enchant;
        }
        return enchants.values().stream()
                .filter(candidate -> candidate.name().toLowerCase(Locale.ROOT).replace(' ', '_').equals(normalized))
                .findFirst()
                .orElse(null);
    }

    public List<Enchant> all() {
        return List.copyOf(enchants.values());
    }

    public int level(ItemStack item, Enchant enchant) {
        return compatible(enchant, item) ? rawLevel(item, enchant) : 0;
    }

    public int rawLevel(ItemStack item, Enchant enchant) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return 0;
        }
        ItemMeta meta = item.getItemMeta();
        int storedLevel = meta.getPersistentDataContainer().getOrDefault(
                enchant.key(), PersistentDataType.INTEGER, 0
        );
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            return Math.max(storedLevel, storageMeta.getStoredEnchantLevel(nativeEnchant(enchant)));
        }
        return Math.max(storedLevel, item.getEnchantmentLevel(nativeEnchant(enchant)));
    }

    public void apply(ItemStack item, Enchant enchant, int level) {
        Enchantment nativeEnchant = nativeEnchant(enchant);
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(enchant.key(), PersistentDataType.INTEGER, level);
        List<String> lore = meta.hasLore() ? new java.util.ArrayList<>(meta.getLore()) : new java.util.ArrayList<>();
        normalizeTooltipLore(lore, enchant, level);
        meta.setLore(lore);
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            storageMeta.addStoredEnchant(nativeEnchant, level, true);
            item.setItemMeta(storageMeta);
        } else {
            item.setItemMeta(meta);
            item.addUnsafeEnchantment(nativeEnchant, level);
        }
    }

    public void remove(ItemStack item, Enchant enchant) {
        if (item == null || enchant == null || !item.hasItemMeta()) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().remove(enchant.key());
        List<String> lore = meta.hasLore() ? new java.util.ArrayList<>(meta.getLore()) : new java.util.ArrayList<>();
        removeTooltipLore(lore, enchant);
        meta.setLore(lore.isEmpty() ? null : lore);
        Enchantment nativeEnchant = nativeEnchant(enchant);
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            storageMeta.removeStoredEnchant(nativeEnchant);
        } else {
            meta.removeEnchant(nativeEnchant);
        }
        item.setItemMeta(meta);
    }

    public ItemStack createBook(Enchant enchant, int level) {
        ItemStack book = new ItemStack(org.bukkit.Material.ENCHANTED_BOOK);
        apply(book, enchant, level);
        return book;
    }

    public ItemStack addTooltipDescriptions(ItemStack item) {
        // Keep the visible lore in sync with the real enchant state without permanently editing the player's item.
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return item;
        }
        ItemStack copy = item.clone();
        ItemMeta meta = copy.getItemMeta();
        if (meta == null) {
            return item;
        }
        boolean canDisplayTooltips = item.getType() == Material.ENCHANTED_BOOK
                || !meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS);
        List<String> lore = meta.hasLore() ? new java.util.ArrayList<>(meta.getLore()) : new java.util.ArrayList<>();
        boolean changed = removeLegacyExcavatorTooltip(lore);
        for (Enchant enchant : enchants.values()) {
            int level = level(item, enchant);
            if (level == 0) {
                if (removeTooltipLore(lore, enchant)) {
                    changed = true;
                }
                continue;
            }
            if (!canDisplayTooltips) {
                continue;
            }
            String tooltip = description(enchant, level);
            if (removeTooltipLore(lore, enchant)) {
                changed = true;
            }
            if (!lore.contains(tooltip)) {
                lore.add(tooltip);
                changed = true;
            }
        }
        if (!changed) {
            return item;
        }
        meta.setLore(lore);
        copy.setItemMeta(meta);
        return copy;
    }

    private String description(Enchant enchant, int level) {
        // These tooltip strings are intentionally short and readable, since they're shown in the item lore.
        String text = switch (enchant.id()) {
            case "excavator" -> "Mines blocks in a 3x3 pattern.";
            case "soulbound" -> "Protects from being dropped on death.";
            case "wisdom" -> "Mobs drops x" + formatModifier(Math.min(1 + 0.5 * level, 3.0)) + " more XP.";
            case "scavenger" -> "Moves all entity's loot directly to your inventory.";
            case "restore" -> (20 + 5 * level) + "% chance to save item from breaking back to "
                    + Math.min(15 + 5 * level, 100) + "%";
            case "speed" -> "Grants permanent Speed " + roman(level) + " effect.";
            case "water_breathing" -> "Grants permanent Water Breathing I effect.";
            case "lightweight" -> "You can safely jump on turtle eggs, farmlands and big dripleaf.";
            case "haste" -> "Grants Haste " + roman(Math.min(3 + level, 10)) + " effect when mining blocks.";
            case "replanter" -> "Automatically replant crops on right click and when harvest.";
            default -> definition(enchant).tooltip();
        };
        return ChatColor.YELLOW + "• " + text;
    }

    private void normalizeTooltipLore(List<String> lore, Enchant enchant, int level) {
        removeTooltipLore(lore, enchant);
        lore.add(description(enchant, level));
    }

    private boolean removeTooltipLore(List<String> lore, Enchant enchant) {
        return lore.removeIf(line -> {
            String plainText = normalizeTooltipText(line);
            if (plainText.matches(java.util.regex.Pattern.quote(enchant.name()) + " [IVXLCDM]+: .*")) {
                return true;
            }
            if (enchant.id().equals("excavator")
                    && isLegacyExcavatorTooltip(plainText)) {
                return true;
            }
            for (int level = 1; level <= enchant.maxLevel(); level++) {
                if (plainText.equals(normalizeTooltipText(description(enchant, level)))) {
                    return true;
                }
            }
            return false;
        });
    }

    private boolean removeLegacyExcavatorTooltip(List<String> lore) {
        return lore.removeIf(line -> isLegacyExcavatorTooltip(normalizeTooltipText(line)));
    }

    private boolean isLegacyExcavatorTooltip(String plainText) {
        return plainText.equals("Mines multiple blocks at once in a certain shape.")
                || plainText.equals("Mines a 3x3 area in the direction you face.")
                || plainText.equals("Mines a 3x3 area in the direction you are facing.")
                || plainText.equals("Mines multiple blocks in a 3x3 area.");
    }

    private String normalizeTooltipText(String line) {
        String plainText = ChatColor.stripColor(line).trim();
        while (plainText.startsWith("• ") || plainText.startsWith("- ")) {
            plainText = plainText.substring(2).trim();
        }
        return plainText;
    }

    private String formatModifier(double value) {
        return value == (long) value ? Long.toString((long) value) : Double.toString(value);
    }

    public Enchantment nativeEnchant(Enchant enchant) {
        Enchantment nativeEnchant = Enchantment.getByKey(enchant.registryKey());
        if (nativeEnchant == null) {
            throw new IllegalStateException("Paper did not register custom enchantment " + enchant.id());
        }
        return nativeEnchant;
    }

    public boolean enabled(Enchant enchant) {
        return plugin.getConfig().getBoolean("enchants." + enchant.id() + ".enabled", true);
    }

    public boolean compatible(Enchant enchant, ItemStack item) {
        if (!enabled(enchant) || item == null || item.getType().isAir()) {
            return false;
        }
        if (item.getType() == Material.BOOK || item.getType() == Material.ENCHANTED_BOOK) {
            return true;
        }
        return definition(enchant).supportedItems().contains(item.getType().name());
    }

    public double chance(Enchant enchant) {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("enchants." + enchant.id());
        double chance = section == null ? 0 : section.getDouble("chance", 0);
        return Double.isFinite(chance) ? Math.clamp(chance, 0, 100) : 0;
    }

    public double enchantingTableChance(Enchant enchant, int offerSlot) {
        if (!enabled(enchant) || !plugin.getConfig().getBoolean("enchanting-table.enabled", true)) {
            return 0;
        }
        double globalMultiplier = plugin.getConfig().getDouble("enchanting-table.chance-multiplier", 1.0);
        double luckPerLevel = plugin.getConfig().getDouble("enchanting-table.luck-per-level", 0.25);
        if (!Double.isFinite(globalMultiplier) || !Double.isFinite(luckPerLevel)) {
            return 0;
        }
        double luckMultiplier = 1 + Math.clamp(offerSlot, 0, 2) * Math.max(0, luckPerLevel);
        return Math.clamp(chance(enchant) * Math.max(0, globalMultiplier) * luckMultiplier, 0, 100);
    }

    private Definition definition(Enchant enchant) {
        return DEFINITIONS.stream()
                .filter(definition -> definition.id().equals(enchant.id()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown enchantment: " + enchant.id()));
    }

    private String roman(int level) {
        if (level <= 0 || level > 10) {
            return Integer.toString(level);
        }
        String[] numerals = {"X", "IX", "V", "IV", "I"};
        int[] values = {10, 9, 5, 4, 1};
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < values.length; index++) {
            while (level >= values[index]) {
                result.append(numerals[index]);
                level -= values[index];
            }
        }
        return result.toString();
    }

    public record Definition(
            String id,
            String name,
            int maxLevel,
            List<String> supportedItems,
            String tooltip
    ) {
    }

    public record Enchant(String id, String name, int maxLevel, NamespacedKey key, NamespacedKey registryKey) {
    }
}
