package fi.MintySway.ultimate_enchants_mod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;

import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The gameplay logic of every enchantment that is not expressed purely as datapack effects.
 * Loader modules and mixins call into this class; it only depends on vanilla code.
 */
public final class EnchantHandlers {
    /** Crop block -> seed item, used by Replanter. */
    private static final Map<Block, Item> CROP_SEEDS = new LinkedHashMap<>();
    private static final List<Runnable> NEXT_TICK = new ArrayList<>();

    private static boolean breakingExcavatorBlocks;
    // Set while a mob killed by a Scavenger weapon is dropping its loot.
    private static LivingEntity scavengerVictim;
    private static ServerPlayer scavengerKiller;

    static {
        CROP_SEEDS.put(Blocks.WHEAT, Items.WHEAT_SEEDS);
        CROP_SEEDS.put(Blocks.CARROTS, Items.CARROT);
        CROP_SEEDS.put(Blocks.POTATOES, Items.POTATO);
        CROP_SEEDS.put(Blocks.BEETROOTS, Items.BEETROOT_SEEDS);
        CROP_SEEDS.put(Blocks.MELON_STEM, Items.MELON_SEEDS);
        CROP_SEEDS.put(Blocks.PUMPKIN_STEM, Items.PUMPKIN_SEEDS);
        CROP_SEEDS.put(Blocks.NETHER_WART, Items.NETHER_WART);
    }

    private EnchantHandlers() {
    }

    // ------------------------------------------------------------------------------------------------------------
    // Ticking
    // ------------------------------------------------------------------------------------------------------------

    /** Called at the end of every server tick. */
    public static void onServerTick(MinecraftServer server) {
        if (!NEXT_TICK.isEmpty()) {
            List<Runnable> tasks = new ArrayList<>(NEXT_TICK);
            NEXT_TICK.clear();
            tasks.forEach(Runnable::run);
        }
        if (server.getTickCount() % 20 == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                applyPassiveEffects(player);
            }
        }
    }

    private static void applyPassiveEffects(ServerPlayer player) {
        int speed = 0;
        boolean waterBreathing = false;
        for (ItemStack stack : equippedItems(player)) {
            speed = Math.max(speed, ModEnchants.level(player.level(), stack, ModEnchants.SPEED));
            waterBreathing |= ModEnchants.level(player.level(), stack, ModEnchants.WATER_BREATHING) > 0;
        }
        if (speed > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, speed - 1, true, false, true));
        }
        if (waterBreathing) {
            player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
        }
    }

    private static List<ItemStack> equippedItems(Player player) {
        List<ItemStack> items = new ArrayList<>();
        for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[]{
                net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
            items.add(player.getItemBySlot(slot));
        }
        items.add(player.getMainHandItem());
        items.add(player.getOffhandItem());
        return items;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Block breaking: Haste, Excavator, Replanter
    // ------------------------------------------------------------------------------------------------------------

    /**
     * @param state the state of the block that was broken
     */
    public static void onBlockBreak(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state,
                                    @Nullable BlockEntity blockEntity) {
        ItemStack tool = player.getMainHandItem();
        int haste = ModEnchants.level(level, tool, ModEnchants.HASTE);
        if (haste > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.HASTE, 100, Math.min(haste + 2, 9), true, false, true));
        }
        if (!breakingExcavatorBlocks && ModEnchants.level(level, tool, ModEnchants.EXCAVATOR) > 0) {
            breakNearbyBlocks(player, level, pos, state, blockEntity, tool);
        }
        if (ModEnchants.level(level, tool, ModEnchants.REPLANTER) > 0) {
            replantCrop(player, level, pos, state);
        }
    }

    private static void breakNearbyBlocks(ServerPlayer player, ServerLevel level, BlockPos center,
                                          BlockState centerState, @Nullable BlockEntity centerEntity, ItemStack tool) {
        if (ModConfig.excavatorDisableOnSneak() && player.isShiftKeyDown()) {
            return;
        }
        if (!canExcavate(level, center, centerState, centerEntity != null, tool)) {
            return;
        }
        Direction.Axis axis = miningAxis(player, center);
        List<BlockPos> plane = new ArrayList<>(8);
        for (int first = -1; first <= 1; first++) {
            for (int second = -1; second <= 1; second++) {
                if (first == 0 && second == 0) {
                    continue;
                }
                plane.add(switch (axis) {
                    case Y -> center.offset(first, 0, second);
                    case X -> center.offset(0, first, second);
                    case Z -> center.offset(first, second, 0);
                });
            }
        }
        breakingExcavatorBlocks = true;
        try {
            for (BlockPos target : plane) {
                // Stop as soon as the tool breaks, otherwise the rest would be mined by hand.
                if (tool.isEmpty() || player.getMainHandItem() != tool) {
                    break;
                }
                BlockState targetState = level.getBlockState(target);
                if (targetState.is(Blocks.OBSIDIAN) && !centerState.is(Blocks.OBSIDIAN)) {
                    continue;
                }
                if (canExcavate(level, target, targetState, level.getBlockEntity(target) != null, tool)) {
                    player.gameMode.destroyBlock(target);
                }
            }
        } finally {
            breakingExcavatorBlocks = false;
        }
    }

    /** The block and face each player last started mining, as reported by the client. */
    private record MiningFace(BlockPos pos, Direction face) {
    }

    private static final Map<ServerPlayer, MiningFace> MINING_FACES = new WeakHashMap<>();

    /** Called when a player starts left-clicking a block; remembers which face they hit. */
    public static void onStartMining(ServerPlayer player, BlockPos pos, @Nullable Direction face) {
        if (face == null) {
            MINING_FACES.remove(player);
        } else {
            MINING_FACES.put(player, new MiningFace(pos.immutable(), face));
        }
    }

    /**
     * The axis the 3x3 plane is perpendicular to. The dominant look axis is unreliable near 45 degrees (looking
     * steeply down at a wall picked the floor plane), so the face the player started mining is used instead.
     * Falls back to a server-side ray, then to the look direction.
     */
    private static Direction.Axis miningAxis(ServerPlayer player, BlockPos center) {
        MiningFace mining = MINING_FACES.get(player);
        if (mining != null && mining.pos().equals(center)) {
            return mining.face().getAxis();
        }
        if (player.pick(player.blockInteractionRange() + 1, 1.0F, false) instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(center)) {
            return hit.getDirection().getAxis();
        }
        Vec3 look = player.getLookAngle();
        double x = Math.abs(look.x);
        double y = Math.abs(look.y);
        double z = Math.abs(look.z);
        if (y >= x && y >= z) {
            return Direction.Axis.Y;
        }
        return x >= z ? Direction.Axis.X : Direction.Axis.Z;
    }

    private static boolean canExcavate(ServerLevel level, BlockPos pos, BlockState state, boolean hasBlockEntity,
                                       ItemStack tool) {
        return !state.isAir()
                && state.getDestroySpeed(level, pos) >= 0
                && state.getFluidState().isEmpty()
                && !hasBlockEntity
                && state.getMenuProvider(level, pos) == null
                && !isInteractive(state)
                && (!state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state));
    }

    /** Blocks with a use action are left alone, like the plugin's "interactable" check. */
    private static boolean isInteractive(BlockState state) {
        return state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS) || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.BUTTONS) || state.is(BlockTags.BEDS) || state.is(BlockTags.ALL_SIGNS)
                || state.is(Blocks.LEVER) || state.is(Blocks.REPEATER) || state.is(Blocks.COMPARATOR)
                || state.is(Blocks.NOTE_BLOCK) || state.is(Blocks.DAYLIGHT_DETECTOR) || state.is(Blocks.CAKE)
                || state.is(Blocks.DRAGON_EGG) || state.is(Blocks.RESPAWN_ANCHOR);
    }

    private static void replantCrop(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        Item seed = CROP_SEEDS.get(state.getBlock());
        // Only fully grown crops are replanted, otherwise immature plants would instantly reset.
        if (seed == null || !isFullyGrown(state)) {
            return;
        }
        Block crop = state.getBlock();
        NEXT_TICK.add(() -> {
            if (!level.getBlockState(pos).isAir() || !player.isAlive()) {
                return;
            }
            BlockState planted = crop.defaultBlockState();
            if (planted.canSurvive(level, pos) && takeOne(player, seed)) {
                level.setBlockAndUpdate(pos, planted);
            }
        });
    }

    private static boolean isFullyGrown(BlockState state) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty age && age.getName().equals("age")) {
                return state.getValue(age) == Collections.max(age.getPossibleValues());
            }
        }
        return false;
    }

    private static boolean takeOne(Player player, Item item) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.is(item)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    /**
     * Right-clicking farmland or soul sand with a Replanter tool plants a matching seed from the inventory.
     *
     * @return true when the interaction was used up
     */
    public static boolean onUseBlock(ServerPlayer player, ServerLevel level, InteractionHand hand, BlockPos clicked) {
        if (hand != InteractionHand.MAIN_HAND) {
            return false;
        }
        BlockState soil = level.getBlockState(clicked);
        if (!soil.is(Blocks.FARMLAND) && !soil.is(Blocks.SOUL_SAND)) {
            return false;
        }
        if (ModEnchants.level(level, player.getMainHandItem(), ModEnchants.REPLANTER) == 0) {
            return false;
        }
        // Holding seeds in the off hand keeps vanilla planting.
        if (CROP_SEEDS.containsValue(player.getOffhandItem().getItem())) {
            return false;
        }
        BlockPos cropPos = clicked.relative(Direction.UP);
        if (!level.getBlockState(cropPos).isAir()) {
            return false;
        }
        for (Map.Entry<Block, Item> entry : CROP_SEEDS.entrySet()) {
            boolean netherWart = entry.getKey() == Blocks.NETHER_WART;
            if (netherWart != soil.is(Blocks.SOUL_SAND)) {
                continue;
            }
            BlockState planted = entry.getKey().defaultBlockState();
            if (!planted.canSurvive(level, cropPos) || !takeOne(player, entry.getValue())) {
                continue;
            }
            level.setBlockAndUpdate(cropPos, planted);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Restore (called from ItemStackMixin)
    // ------------------------------------------------------------------------------------------------------------

    /**
     * Lets a damaged item survive a fatal hit by rolling a chance to keep part of its durability.
     * The enchantment is consumed when it triggers.
     *
     * @return true when the damage was absorbed and the damage call must be cancelled
     */
    public static boolean tryRestore(ServerLevel level, ItemStack stack, int damage) {
        int restoreLevel = ModEnchants.level(level, stack, ModEnchants.RESTORE);
        if (restoreLevel == 0 || !stack.isDamageableItem() || damage <= 0) {
            return false;
        }
        int maxDamage = stack.getMaxDamage();
        if (stack.getDamageValue() + damage < maxDamage) {
            return false;
        }
        if (level.getRandom().nextDouble() * 100 >= 20 + 5 * restoreLevel) {
            return false;
        }
        int remainingPercent = Math.min(100, 15 + 5 * restoreLevel);
        stack.setDamageValue(maxDamage * (100 - remainingPercent) / 100);
        EnchantmentHelper.updateEnchantments(stack, enchantments ->
                enchantments.removeIf(holder -> holder.is(ModEnchants.RESTORE)));
        return true;
    }

    // ------------------------------------------------------------------------------------------------------------
    // Scavenger (called from LivingEntityMixin / EntityMixin)
    // ------------------------------------------------------------------------------------------------------------

    public static void beginDeathLoot(LivingEntity victim, DamageSource source) {
        scavengerVictim = null;
        scavengerKiller = null;
        if (!(source.getEntity() instanceof ServerPlayer killer)) {
            return;
        }
        if (victim instanceof Player && ModConfig.scavengerIgnorePlayers()) {
            return;
        }
        if (ModEnchants.level(killer.level(), killer.getMainHandItem(), ModEnchants.SCAVENGER) > 0) {
            scavengerVictim = victim;
            scavengerKiller = killer;
        }
    }

    public static void endDeathLoot() {
        scavengerVictim = null;
        scavengerKiller = null;
    }

    /**
     * @return true when the whole stack went to the killer's inventory and must not be dropped
     */
    public static boolean captureDrop(Entity dropper, ItemStack stack) {
        if (scavengerKiller == null || dropper != scavengerVictim || stack.isEmpty()) {
            return false;
        }
        scavengerKiller.getInventory().add(stack);
        return stack.isEmpty();
    }

    // ------------------------------------------------------------------------------------------------------------
    // Soulbound
    // ------------------------------------------------------------------------------------------------------------

    // Soulbound items are held back while the inventory drops, then restored into the same slots; the player clone
    // step copies them over, so they also survive a disconnect while dead.
    private static final List<Object[]> HELD_SOULBOUND = new ArrayList<>();

    /** Called at the start of Inventory.dropAll: sets Soulbound items aside so they are not dropped. */
    public static void holdSoulbound(Player player) {
        HELD_SOULBOUND.clear();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && ModEnchants.level(player.level(), stack, ModEnchants.SOULBOUND) > 0) {
                HELD_SOULBOUND.add(new Object[] {slot, stack});
                inventory.setItem(slot, ItemStack.EMPTY);
            }
        }
    }

    /** Called at the end of Inventory.dropAll: puts the held items back. */
    public static void releaseSoulbound(Player player) {
        for (Object[] held : HELD_SOULBOUND) {
            player.getInventory().setItem((Integer) held[0], (ItemStack) held[1]);
        }
        HELD_SOULBOUND.clear();
    }

    /** Called when a player is cloned for respawn: carries Soulbound items over to the new player. */
    public static void copySoulbound(ServerPlayer from, ServerPlayer to) {
        Inventory source = from.getInventory();
        for (int slot = 0; slot < source.getContainerSize(); slot++) {
            ItemStack stack = source.getItem(slot);
            if (!stack.isEmpty() && to.getInventory().getItem(slot).isEmpty()
                    && ModEnchants.level(from.level(), stack, ModEnchants.SOULBOUND) > 0) {
                to.getInventory().setItem(slot, stack.copy());
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------
    // Enchanting table and structure loot (called from EnchantmentMenuMixin / container mixins)
    // ------------------------------------------------------------------------------------------------------------

    /**
     * Rolls each custom enchantment independently, on top of what the vanilla enchanting table already applied.
     * Items only receive enchantments they support; enchanted books accept all of them.
     *
     * @param result the item that now sits in the table's input slot
     * @param offer  the clicked offer, 0 to 2
     */
    public static void onTableEnchant(ServerPlayer player, ItemStack result, int offer) {
        if (result.isEmpty()) {
            return;
        }
        boolean book = result.is(Items.ENCHANTED_BOOK);
        ServerLevel level = player.level();
        for (String id : ModEnchants.IDS) {
            double chance = ModConfig.enchantingTableChance(id, offer);
            Holder<Enchantment> holder = chance <= 0 ? null : ModEnchants.holder(level, ModEnchants.byId(id)).orElse(null);
            if (holder == null || (!book && !holder.value().isSupportedItem(result))) {
                continue;
            }
            ItemEnchantments existing = result.getOrDefault(
                    book ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            if (existing.getLevel(holder) > 0 || !compatibleWithAll(holder, existing)
                    || player.getRandom().nextDouble() * 100 >= chance) {
                continue;
            }
            if (book) {
                ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(existing);
                stored.set(holder, 1);
                result.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
            } else {
                result.enchant(holder, 1);
            }
        }
    }

    /** True when a non-book stack carries one of our enchantments on an item type it does not support. */
    public static boolean hasMisplacedEnchant(ItemStack stack) {
        if (stack.isEmpty() || stack.is(Items.ENCHANTED_BOOK)) {
            return false;
        }
        for (Holder<Enchantment> holder : stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet()) {
            boolean ours = holder.unwrapKey().map(key -> key.identifier().getNamespace().equals(Constants.MOD_ID)).orElse(false);
            if (ours && !holder.value().isSupportedItem(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Honours every enchantment's exclusive set (vanilla and datapack-defined), so no disallowed combo is created. */
    private static boolean compatibleWithAll(Holder<Enchantment> candidate, ItemEnchantments existing) {
        for (Holder<Enchantment> other : existing.keySet()) {
            if (!other.equals(candidate) && !Enchantment.areCompatible(candidate, other)) {
                return false;
            }
        }
        return true;
    }

    // The loot table a container is currently unpacking, if it is a vanilla structure chest.
    private static ResourceKey<LootTable> unpackingTable;

    public static void beginUnpack(@Nullable ResourceKey<LootTable> table) {
        unpackingTable = table;
    }

    /** After a container has filled from its loot table: sometimes slip a random custom book into a free slot. */
    public static void endUnpack(Container container, @Nullable Level level) {
        ResourceKey<LootTable> table = unpackingTable;
        unpackingTable = null;
        if (table == null || level == null
                || !table.identifier().getNamespace().equals("minecraft")
                || !table.identifier().getPath().startsWith("chests/")) {
            return;
        }
        double chance = ModConfig.lootChance();
        RandomSource random = level.getRandom();
        if (chance <= 0 || random.nextDouble() * 100 >= chance) {
            return;
        }
        List<String> available = ModEnchants.IDS.stream().filter(ModConfig::enabled).toList();
        List<Integer> freeSlots = new ArrayList<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).isEmpty()) {
                freeSlots.add(slot);
            }
        }
        if (available.isEmpty() || freeSlots.isEmpty()) {
            return;
        }
        Holder<Enchantment> holder = ModEnchants.holder(level, ModEnchants.byId(available.get(random.nextInt(available.size())))).orElse(null);
        if (holder == null) {
            return;
        }
        int bookLevel = 1 + random.nextInt(holder.value().getMaxLevel());
        container.setItem(freeSlots.get(random.nextInt(freeSlots.size())),
                ModEnchants.book(new EnchantmentInstance(holder, bookLevel)));
    }

    // ------------------------------------------------------------------------------------------------------------
    // Lightweight
    // ------------------------------------------------------------------------------------------------------------

    public static boolean hasLightweight(@Nullable Entity entity) {
        return entity instanceof LivingEntity living
                && ModEnchants.level(living.level(), living.getItemBySlot(EquipmentSlot.FEET), ModEnchants.LIGHTWEIGHT) > 0;
    }
}
