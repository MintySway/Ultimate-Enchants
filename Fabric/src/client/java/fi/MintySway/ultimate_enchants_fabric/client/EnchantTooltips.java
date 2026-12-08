package fi.MintySway.ultimate_enchants_fabric.client;

import fi.MintySway.ultimate_enchants_fabric.Constants;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;

/** The short description line shown under each Ultimate Enchants enchantment in a tooltip. */
public final class EnchantTooltips {
    private EnchantTooltips() {
    }

    /** @return the description line, or null when the enchantment is not one of ours */
    public static @Nullable Component description(Holder<Enchantment> enchantment, int level) {
        String id = enchantment.unwrapKey()
                .filter(key -> key.identifier().getNamespace().equals(Constants.MOD_ID))
                .map(key -> key.identifier().getPath())
                .orElse(null);
        if (id == null) {
            return null;
        }
        return Component.literal("• ").append(text(id, level)).withStyle(ChatFormatting.YELLOW);
    }

    private static Component text(String id, int level) {
        String key = "enchantment." + Constants.MOD_ID + "." + id + ".desc";
        return switch (id) {
            // Matches the linear XP factor in data/ultimate_enchants_mod/enchantment/wisdom.json.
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
