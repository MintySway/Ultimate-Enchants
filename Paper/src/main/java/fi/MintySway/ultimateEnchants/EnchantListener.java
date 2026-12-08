package fi.MintySway.ultimateEnchants;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.inventory.PrepareGrindstoneEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class EnchantListener implements Listener {
    private final UltimateEnchants plugin;
    private final CustomEnchantments enchants;
    private final Map<UUID, List<ItemStack>> soulboundItems = new HashMap<>();
    private final Map<Material, Material> cropSeeds = new EnumMap<>(Material.class);
    private boolean breakingExcavatorBlocks;

    public EnchantListener(UltimateEnchants plugin, CustomEnchantments enchants) {
        this.plugin = plugin;
        this.enchants = enchants;
        // Crop block -> seed item mapping for the replanter enchant.
        cropSeeds.put(Material.WHEAT, Material.WHEAT_SEEDS);
        cropSeeds.put(Material.CARROTS, Material.CARROT);
        cropSeeds.put(Material.POTATOES, Material.POTATO);
        cropSeeds.put(Material.BEETROOTS, Material.BEETROOT_SEEDS);
        cropSeeds.put(Material.MELON_STEM, Material.MELON_SEEDS);
        cropSeeds.put(Material.PUMPKIN_STEM, Material.PUMPKIN_SEEDS);
        cropSeeds.put(Material.NETHER_WART, Material.NETHER_WART);

        // Simple passive tick for armor/held-item effects that need to keep updating.
        Bukkit.getScheduler().runTaskTimer(plugin, this::applyPassiveEffects, 20L, 20L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        ItemStack item = event.getItem();
        // Books get custom enchantments written into their stored enchant list instead of the item directly.
        boolean book = item.getType() == Material.BOOK || item.getType() == Material.ENCHANTED_BOOK;
        for (CustomEnchantments.Enchant enchant : enchants.all()) {
            double chance = enchants.enchantingTableChance(enchant, event.whichButton());
            if ((!book && !enchants.compatible(enchant, item))
                    || chance <= 0
                    || enchants.level(item, enchant) > 0) {
                continue;
            }
            if (ThreadLocalRandom.current().nextDouble(100) < chance) {
                int level = 1;
                event.getEnchantsToAdd().put(enchants.nativeEnchant(enchant), level);
                if (!book) {
                    enchants.apply(item, enchant, level);
                }
            }
        }
        if (book) {
            ItemStack result = new ItemStack(Material.ENCHANTED_BOOK);
            for (CustomEnchantments.Enchant enchant : enchants.all()) {
                Integer level = event.getEnchantsToAdd().get(enchants.nativeEnchant(enchant));
                if (level != null && enchants.enabled(enchant)) {
                    enchants.apply(result, enchant, level);
                }
            }
            org.bukkit.inventory.meta.EnchantmentStorageMeta resultMeta =
                    (org.bukkit.inventory.meta.EnchantmentStorageMeta) result.getItemMeta();
            event.getEnchantsToAdd().forEach((enchantment, level) -> {
                if (enchants.all().stream().noneMatch(custom -> enchants.nativeEnchant(custom).equals(enchantment))) {
                    resultMeta.addStoredEnchant(enchantment, level, true);
                }
            });
            result.setItemMeta(resultMeta);
            event.setItem(result);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareGrindstone(PrepareGrindstoneEvent event) {
        ItemStack result = event.getResult();
        if (result == null || result.getType().isAir()) {
            return;
        }

        ItemStack cleanedResult = result.clone();
        for (CustomEnchantments.Enchant enchant : enchants.all()) {
            enchants.remove(cleanedResult, enchant);
        }
        event.setResult(cleanedResult);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVanillaChestLoot(LootGenerateEvent event) {
        if (event.isPlugin() || event.getLootTable().getKey() == null
                || !event.getLootTable().getKey().getNamespace().equals("minecraft")
                || !event.getLootTable().getKey().getKey().startsWith("chests/")) {
            return;
        }
        double chance = plugin.getConfig().getDouble("loot-chance", 0.5);
        if (chance <= 0 || ThreadLocalRandom.current().nextDouble(100) >= chance) {
            return;
        }
        List<CustomEnchantments.Enchant> available = enchants.all().stream()
                .filter(enchants::enabled)
                .toList();
        if (available.isEmpty()) {
            return;
        }
        CustomEnchantments.Enchant enchant = available.get(ThreadLocalRandom.current().nextInt(available.size()));
        int level = ThreadLocalRandom.current().nextInt(1, enchant.maxLevel() + 1);
        event.getLoot().add(enchants.createBook(enchant, level));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        int haste = enchants.level(tool, enchants.get("haste"));
        if (haste > 0) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 100, Math.min(haste + 2, 9),
                    true, false, true));
        }
        int excavator = enchants.level(tool, enchants.get("excavator"));
        if (!breakingExcavatorBlocks && excavator > 0) {
            breakNearbyBlocks(event, player);
        }
        if (enchants.level(tool, enchants.get("replanter")) > 0) {
            replantCrop(event, player);
        }
    }

    private void breakNearbyBlocks(BlockBreakEvent event, Player player) {
        Block center = event.getBlock();
        Material centerType = center.getType();
        // Excavator is aimed by the player's look direction, so the affected blocks are based on the facing plane.
        if (plugin.getConfig().getBoolean("excavator.disable-on-sneak", true) && player.isSneaking()) {
            return;
        }
        if (centerType.isAir() || centerType.getHardness() < 0
                || center.isLiquid() || center.getState() instanceof org.bukkit.block.Container
                || center.getDrops(player.getInventory().getItemInMainHand()).isEmpty()
                || (centerType.isInteractable() && centerType != Material.REDSTONE_ORE
                && centerType != Material.DEEPSLATE_REDSTONE_ORE)) {
            return;
        }
        org.bukkit.util.Vector direction = player.getEyeLocation().getDirection();
        double x = Math.abs(direction.getX());
        double y = Math.abs(direction.getY());
        double z = Math.abs(direction.getZ());
        List<Block> plane = new ArrayList<>(8);
        for (int first = -1; first <= 1; first++) {
            for (int second = -1; second <= 1; second++) {
                if (first == 0 && second == 0) {
                    continue;
                }
                Block target;
                if (y >= x && y >= z) {
                    target = center.getRelative(first, 0, second);
                } else if (x >= z) {
                    target = center.getRelative(0, first, second);
                } else {
                    target = center.getRelative(first, second, 0);
                }
                plane.add(target);
            }
        }
        breakingExcavatorBlocks = true;
        try {
            for (Block target : plane) {
                Material targetType = target.getType();
                if (targetType.isAir() || targetType.getHardness() < 0 || target.isLiquid()
                        || target.getState() instanceof org.bukkit.block.Container
                        || (targetType.isInteractable() && targetType != Material.REDSTONE_ORE
                        && targetType != Material.DEEPSLATE_REDSTONE_ORE)
                        || target.getDrops(player.getInventory().getItemInMainHand()).isEmpty()
                        || (targetType == Material.OBSIDIAN && targetType != centerType)
                        || targetType == Material.BEDROCK || targetType == Material.END_PORTAL
                        || targetType == Material.END_PORTAL_FRAME) {
                    continue;
                }
                player.breakBlock(target);
            }
        } finally {
            breakingExcavatorBlocks = false;
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnvilResult(PrepareAnvilEvent event) {
        ItemStack result = event.getResult();
        if (result == null || result.getType().isAir()) {
            return;
        }
        for (CustomEnchantments.Enchant enchant : enchants.all()) {
            int level = enchants.rawLevel(result, enchant);
            if (level > 0) {
                if (!enchants.compatible(enchant, result)) {
                    event.setResult(null);
                    return;
                }
                enchants.apply(result, enchant, level);
            }
        }
        event.setResult(result);
    }

    private void replantCrop(BlockBreakEvent event, Player player) {
        Block block = event.getBlock();
        // Only fully grown crops are worth replanting; otherwise it would instantly reset immature plants.
        if (!(block.getBlockData() instanceof Ageable ageable) || ageable.getAge() != ageable.getMaximumAge()) {
            return;
        }
        Material cropType = block.getType();
        Material seed = cropSeeds.get(cropType);
        if (seed == null) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!block.getType().isAir()) {
                return;
            }
            int seedSlot = player.getInventory().first(seed);
            if (seedSlot < 0) {
                return;
            }
            ItemStack seeds = player.getInventory().getItem(seedSlot);
            if (seeds.getAmount() == 1) {
                player.getInventory().setItem(seedSlot, null);
            } else {
                seeds.setAmount(seeds.getAmount() - 1);
            }
            block.setType(cropType);
            if (block.getBlockData() instanceof Ageable replanted) {
                replanted.setAge(0);
                block.setBlockData(replanted);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onReplanterInteract(PlayerInteractEvent event) {
        // This lets the tool auto-place a crop when the player right-clicks a till or soul sand block.
        if (event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null
                || (event.getClickedBlock().getType() != Material.FARMLAND
                && event.getClickedBlock().getType() != Material.SOUL_SAND)) {
            return;
        }
        Material soil = event.getClickedBlock().getType();
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (enchants.level(tool, enchants.get("replanter")) == 0) {
            return;
        }
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (cropSeeds.containsValue(offHand.getType())) {
            return;
        }
        Block cropBlock = event.getClickedBlock().getRelative(org.bukkit.block.BlockFace.UP);
        if (!cropBlock.getType().isAir()) {
            return;
        }
        for (Map.Entry<Material, Material> entry : cropSeeds.entrySet()) {
            boolean netherWart = entry.getKey() == Material.NETHER_WART;
            if (netherWart != (soil == Material.SOUL_SAND)) {
                continue;
            }
            int slot = player.getInventory().first(entry.getValue());
            if (slot < 0) {
                continue;
            }
            ItemStack seeds = player.getInventory().getItem(slot);
            if (seeds == null || seeds.getAmount() < 1) {
                continue;
            }
            if (seeds.getAmount() == 1) {
                player.getInventory().setItem(slot, null);
            } else {
                seeds.setAmount(seeds.getAmount() - 1);
            }
            cropBlock.setType(entry.getKey());
            if (cropBlock.getBlockData() instanceof Ageable ageable) {
                ageable.setAge(0);
                cropBlock.setBlockData(ageable);
            }
            event.setCancelled(true);
            return;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent event) {
        // Restore lets a damaged item survive a fatal hit by rolling a chance to keep a bit of durability.
        ItemStack item = event.getItem();
        int level = enchants.level(item, enchants.get("restore"));
        if (level == 0 || !(item.getItemMeta() instanceof Damageable damageable)) {
            return;
        }
        int maxDurability = item.getType().getMaxDurability();
        if (maxDurability <= 0 || damageable.getDamage() + event.getDamage() < maxDurability) {
            return;
        }
        double chance = 20 + 5 * level;
        if (ThreadLocalRandom.current().nextDouble(100) >= chance) {
            return;
        }
        int remainingDurabilityPercent = Math.min(100, 15 + 5 * level);
        damageable.setDamage(maxDurability * (100 - remainingDurabilityPercent) / 100);
        item.setItemMeta(damageable);
        enchants.remove(item, enchants.get("restore"));
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMobDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        ItemStack weapon = killer.getInventory().getItemInMainHand();
        int wisdomLevel = enchants.level(weapon, enchants.get("wisdom"));
        if (wisdomLevel > 0) {
            double multiplier = Math.min(1 + 0.5 * wisdomLevel, 3.0);
            event.setDroppedExp((int) Math.ceil(event.getDroppedExp() * multiplier));
        }
        int scavengerLevel = enchants.level(weapon, enchants.get("scavenger"));
        if (scavengerLevel == 0 || (event.getEntity() instanceof Player
                && plugin.getConfig().getBoolean("scavenger.ignore-players", false))) {
            return;
        }
        List<ItemStack> overflowDrops = new ArrayList<>();
        for (ItemStack drop : event.getDrops()) {
            overflowDrops.addAll(killer.getInventory().addItem(drop.clone()).values());
        }
        event.getDrops().clear();
        event.getDrops().addAll(overflowDrops);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLightweightBlockChange(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || entity.isSneaking()) {
            return;
        }
        ItemStack boots = entity.getEquipment() == null ? null : entity.getEquipment().getBoots();
        if (enchants.level(boots, enchants.get("lightweight")) == 0) {
            return;
        }
        Material origin = event.getBlock().getType();
        if ((origin == Material.FARMLAND && event.getTo() == Material.DIRT)
                || (origin == Material.BIG_DRIPLEAF && event.getTo() == Material.BIG_DRIPLEAF)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLightweightInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL || event.getClickedBlock() == null
                || event.getClickedBlock().getType() != Material.TURTLE_EGG) {
            return;
        }
        ItemStack boots = event.getPlayer().getInventory().getBoots();
        if (enchants.level(boots, enchants.get("lightweight")) > 0) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        // Soulbound items are saved out of the death drops and restored on respawn instead of being lost forever.
        if (event.getKeepInventory()) {
            return;
        }
        List<ItemStack> retained = new ArrayList<>();
        event.getDrops().removeIf(item -> {
            boolean soulbound = enchants.level(item, enchants.get("soulbound")) > 0;
            if (soulbound) {
                retained.add(item.clone());
            }
            return soulbound;
        });
        if (!retained.isEmpty()) {
            soulboundItems.put(event.getEntity().getUniqueId(), retained);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        // The player gets their saved gear back once they're back in the world, with leftovers dropped naturally if the inventory is full.
        List<ItemStack> retained = soulboundItems.remove(event.getPlayer().getUniqueId());
        if (retained == null || retained.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (ItemStack item : retained) {
                Map<Integer, ItemStack> overflow = event.getPlayer().getInventory().addItem(item);
                overflow.values().forEach(leftover -> event.getPlayer().getWorld()
                        .dropItemNaturally(event.getPlayer().getLocation(), leftover));
            }
        });
    }

    private void applyPassiveEffects() {
        // This is the main tick loop for passive enchant effects; it keeps things simple instead of repeating checks everywhere.
        for (Player player : Bukkit.getOnlinePlayers()) {
            int speed = 0;
            boolean waterBreathing = false;
            for (ItemStack item : equippedItems(player)) {
                speed = Math.max(speed, enchants.level(item, enchants.get("speed")));
                waterBreathing |= enchants.level(item, enchants.get("water_breathing")) > 0;
            }
            addEffect(player, PotionEffectType.SPEED, speed - 1);
            if (waterBreathing) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 60, 0, true, false, true));
            }
        }
    }

    private List<ItemStack> equippedItems(Player player) {
        List<ItemStack> items = new ArrayList<>(Arrays.asList(player.getInventory().getArmorContents()));
        items.add(player.getInventory().getItemInMainHand());
        items.add(player.getInventory().getItemInOffHand());
        return items;
    }

    private void addEffect(Player player, PotionEffectType type, int amplifier) {
        if (amplifier >= 0) {
            player.addPotionEffect(new PotionEffect(type, 60, amplifier, true, false, true));
        }
    }
}
