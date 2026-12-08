package fi.MintySway.ultimate_enchants_fabric;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ModEnchants {
    public static final ResourceKey<Enchantment> EXCAVATOR = key("excavator");
    public static final ResourceKey<Enchantment> SOULBOUND = key("soulbound");
    public static final ResourceKey<Enchantment> WISDOM = key("wisdom");
    public static final ResourceKey<Enchantment> SCAVENGER = key("scavenger");
    public static final ResourceKey<Enchantment> RESTORE = key("restore");
    public static final ResourceKey<Enchantment> SPEED = key("speed");
    public static final ResourceKey<Enchantment> WATER_BREATHING = key("water_breathing");
    public static final ResourceKey<Enchantment> LIGHTWEIGHT = key("lightweight");
    public static final ResourceKey<Enchantment> HASTE = key("haste");
    public static final ResourceKey<Enchantment> REPLANTER = key("replanter");

    public static final List<String> IDS = List.of("excavator", "soulbound", "wisdom", "scavenger", "restore",
            "speed", "water_breathing", "lightweight", "haste", "replanter");

    private ModEnchants() {
    }

    private static ResourceKey<Enchantment> key(String id) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(Constants.MOD_ID, id));
    }

    /** Finds an enchantment by id; spaces and case are tolerated, like the original plugin's lookup. */
    public static ResourceKey<Enchantment> byId(String id) {
        String normalized = id.toLowerCase(Locale.ROOT).replace(' ', '_');
        return IDS.contains(normalized) ? key(normalized) : null;
    }

    public static Optional<Holder.Reference<Enchantment>> holder(Level level, ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key);
    }

    /** True for enchantments that belong to this mod. */
    public static boolean isOurs(Holder<Enchantment> holder) {
        return holder.unwrapKey().map(key -> key.identifier().getNamespace().equals(Constants.MOD_ID)).orElse(false);
    }

    /** Level of the enchantment on the stack, or 0 when it is disabled, absent or not valid for that item. */
    public static int level(Level level, ItemStack stack, ResourceKey<Enchantment> key) {
        if (stack == null || stack.isEmpty() || !ModConfig.enabled(key.identifier().getPath())) {
            return 0;
        }
        Holder<Enchantment> holder = holder(level, key).orElse(null);
        if (holder == null) {
            return 0;
        }
        int found = EnchantmentHelper.getItemEnchantmentLevel(holder, stack);
        return found > 0 && holder.value().isSupportedItem(stack) ? found : 0;
    }
}
