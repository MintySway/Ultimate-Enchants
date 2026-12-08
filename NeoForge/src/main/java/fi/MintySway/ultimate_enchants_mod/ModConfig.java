package fi.MintySway.ultimate_enchants_mod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fi.MintySway.ultimate_enchants_mod.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Small JSON config, loaded from {@code config/ultimate_enchants_mod.json}; mirrors the plugin's config.yml.
 */
public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Double> DEFAULT_CHANCE = Map.of("soulbound", 1.0, "wisdom", 3.0);
    private static final Map<String, Boolean> ENABLED = new HashMap<>();
    private static final Map<String, Double> CHANCE = new HashMap<>();
    private static boolean excavatorDisableOnSneak = true;
    private static boolean scavengerIgnorePlayers = false;
    private static boolean tableEnabled = true;
    private static double tableChanceMultiplier = 1.0;
    private static double tableLuckPerLevel = 0.25;
    private static double lootChance = 0.5;

    private ModConfig() {
    }

    public static boolean enabled(String id) {
        return ENABLED.getOrDefault(id, true);
    }

    /** Base percentage chance for the enchant to be added on each enchanting-table use. */
    public static double chance(String id) {
        return CHANCE.getOrDefault(id, DEFAULT_CHANCE.getOrDefault(id, 2.0));
    }

    /** Chance in percent for the given enchant on the given enchanting-table offer (0 to 2). */
    public static double enchantingTableChance(String id, int offerSlot) {
        if (!enabled(id) || !tableEnabled) {
            return 0;
        }
        double luck = 1 + Math.clamp(offerSlot, 0, 2) * Math.max(0, tableLuckPerLevel);
        return Math.clamp(chance(id) * Math.max(0, tableChanceMultiplier) * luck, 0, 100);
    }

    /** Chance in percent for a custom book to appear in a vanilla structure chest. */
    public static double lootChance() {
        return lootChance;
    }

    public static boolean excavatorDisableOnSneak() {
        return excavatorDisableOnSneak;
    }

    public static boolean scavengerIgnorePlayers() {
        return scavengerIgnorePlayers;
    }

    public static void load() {
        Path file = Services.PLATFORM.getConfigDir().resolve(Constants.MOD_ID + ".json");
        ENABLED.clear();
        CHANCE.clear();
        excavatorDisableOnSneak = true;
        scavengerIgnorePlayers = false;
        tableEnabled = true;
        tableChanceMultiplier = 1.0;
        tableLuckPerLevel = 0.25;
        lootChance = 0.5;
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonElement root = JsonParser.parseReader(reader);
                if (root.isJsonObject()) {
                    read(root.getAsJsonObject());
                }
            } catch (IOException | RuntimeException e) {
                Constants.LOG.error("Failed to read {}, using defaults", file, e);
            }
        }
        save(file);
    }

    private static void read(JsonObject root) {
        JsonObject enchants = object(root, "enchants");
        if (enchants != null) {
            enchants.entrySet().forEach(entry -> {
                JsonElement value = entry.getValue();
                if (value.isJsonPrimitive()) { // older single-boolean format
                    ENABLED.put(entry.getKey(), value.getAsBoolean());
                } else if (value.isJsonObject()) {
                    JsonObject section = value.getAsJsonObject();
                    if (section.has("enabled")) {
                        ENABLED.put(entry.getKey(), section.get("enabled").getAsBoolean());
                    }
                    if (section.has("chance")) {
                        CHANCE.put(entry.getKey(), section.get("chance").getAsDouble());
                    }
                }
            });
        }
        JsonObject excavator = object(root, "excavator");
        if (excavator != null && excavator.has("disable_on_sneak")) {
            excavatorDisableOnSneak = excavator.get("disable_on_sneak").getAsBoolean();
        }
        JsonObject scavenger = object(root, "scavenger");
        if (scavenger != null && scavenger.has("ignore_players")) {
            scavengerIgnorePlayers = scavenger.get("ignore_players").getAsBoolean();
        }
        JsonObject table = object(root, "enchanting_table");
        if (table != null) {
            if (table.has("enabled")) {
                tableEnabled = table.get("enabled").getAsBoolean();
            }
            if (table.has("chance_multiplier")) {
                tableChanceMultiplier = finite(table.get("chance_multiplier").getAsDouble(), 1.0);
            }
            if (table.has("luck_per_level")) {
                tableLuckPerLevel = finite(table.get("luck_per_level").getAsDouble(), 0.25);
            }
        }
        if (root.has("loot_chance")) {
            lootChance = finite(root.get("loot_chance").getAsDouble(), 0.5);
        }
    }

    private static JsonObject object(JsonObject parent, String key) {
        return parent.has(key) && parent.get(key).isJsonObject() ? parent.getAsJsonObject(key) : null;
    }

    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static void save(Path file) {
        JsonObject root = new JsonObject();
        JsonObject enchants = new JsonObject();
        for (String id : ModEnchants.IDS) {
            JsonObject section = new JsonObject();
            section.addProperty("enabled", enabled(id));
            section.addProperty("chance", chance(id));
            enchants.add(id, section);
        }
        root.add("enchants", enchants);
        JsonObject excavator = new JsonObject();
        excavator.addProperty("disable_on_sneak", excavatorDisableOnSneak);
        root.add("excavator", excavator);
        JsonObject scavenger = new JsonObject();
        scavenger.addProperty("ignore_players", scavengerIgnorePlayers);
        root.add("scavenger", scavenger);
        JsonObject table = new JsonObject();
        table.addProperty("enabled", tableEnabled);
        table.addProperty("chance_multiplier", tableChanceMultiplier);
        table.addProperty("luck_per_level", tableLuckPerLevel);
        root.add("enchanting_table", table);
        root.addProperty("loot_chance", lootChance);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(root));
        } catch (IOException e) {
            Constants.LOG.error("Failed to write {}", file, e);
        }
    }
}
