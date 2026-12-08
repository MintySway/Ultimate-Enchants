package fi.MintySway.ultimate_enchants_mod;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.List;

/** Adds a short description line under the item for each Ultimate Enchants enchantment it carries. */
public final class EnchantTooltips {
    private EnchantTooltips() {
    }

    public static void append(ItemStack stack, List<Component> lines) {
        TooltipDisplay display = stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        if (display.shows(DataComponents.ENCHANTMENTS)) {
            add(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY), lines);
        }
        if (display.shows(DataComponents.STORED_ENCHANTMENTS)) {
            add(stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY), lines);
        }
    }

    private static void add(ItemEnchantments enchantments, List<Component> lines) {
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            String id = entry.getKey().unwrapKey()
                    .filter(key -> key.identifier().getNamespace().equals(Constants.MOD_ID))
                    .map(key -> key.identifier().getPath())
                    .orElse(null);
            if (id != null) {
                lines.add(Component.literal("• ").append(description(id, entry.getIntValue()))
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    private static Component description(String id, int level) {
        String key = "enchantment." + Constants.MOD_ID + "." + id + ".desc";
        return switch (id) {
            case "wisdom" -> Component.translatable(key, formatModifier(1 + 0.5 * level));
            case "restore" -> Component.translatable(key, 20 + 5 * level, Math.min(15 + 5 * level, 100));
            case "speed" -> Component.translatable(key, roman(level));
            case "haste" -> Component.translatable(key, roman(Math.min(3 + level, 10)));
            default -> Component.translatable(key);
        };
    }

    private static String formatModifier(double value) {
        return value == (long) value ? Long.toString((long) value) : Double.toString(value);
    }

    private static String roman(int level) {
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
}
