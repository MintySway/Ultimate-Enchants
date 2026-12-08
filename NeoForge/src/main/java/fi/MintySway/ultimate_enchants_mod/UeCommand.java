package fi.MintySway.ultimate_enchants_mod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** {@code /ue list|enchant|book|reload}, the same admin tooling the plugin offered. */
public final class UeCommand {
    private static final SuggestionProvider<CommandSourceStack> ENCHANT_IDS =
            (context, builder) -> SharedSuggestionProvider.suggest(ModEnchants.IDS, builder);

    private UeCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ue")
                .requires(net.minecraft.commands.Commands.hasPermission(net.minecraft.commands.Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").executes(UeCommand::list))
                .then(Commands.literal("reload").executes(UeCommand::reload))
                .then(target("enchant", false))
                .then(target("book", true)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> target(String name, boolean book) {
        RequiredArgumentBuilder<CommandSourceStack, String> enchant = Commands
                .argument("enchant", StringArgumentType.word())
                .suggests(ENCHANT_IDS)
                .executes(context -> apply(context, 1, book))
                .then(Commands.argument("level", IntegerArgumentType.integer(1))
                        .executes(context -> apply(context, IntegerArgumentType.getInteger(context, "level"), book)));
        return Commands.literal(name).then(enchant);
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.literal("Custom enchants: ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(String.join(", ", ModEnchants.IDS)).withStyle(ChatFormatting.YELLOW)), false);
        return ModEnchants.IDS.size();
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        ModConfig.load();
        context.getSource().sendSuccess(() ->
                Component.literal("Ultimate Enchants config reloaded.").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int apply(CommandContext<CommandSourceStack> context, int level, boolean book)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ResourceKey<Enchantment> key = ModEnchants.byId(StringArgumentType.getString(context, "enchant"));
        if (key == null) {
            return fail(source, "Unknown enchant. Use /ue list.");
        }
        Holder<Enchantment> holder = ModEnchants.holder(player.level(), key).orElse(null);
        if (holder == null) {
            return fail(source, "That enchantment is not registered. Is the datapack loaded?");
        }
        int max = holder.value().getMaxLevel();
        if (level > max) {
            return fail(source, "Level must be from 1 to " + max + ".");
        }
        String name = key.identifier().getPath();

        if (book) {
            ItemStack stack = ModEnchants.book(new EnchantmentInstance(holder, level));
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
            return success(source, "Gave you " + name + " " + level + " book.");
        }

        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return fail(source, "Hold the item you want to enchant.");
        }
        if (held.is(Items.BOOK)) {
            if (held.getCount() != 1) {
                return fail(source, "Hold a single book to convert it into an enchanted book.");
            }
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    ModEnchants.book(new EnchantmentInstance(holder, level)));
            return success(source, "Applied " + name + " " + level + " to an enchanted book.");
        }
        if (held.is(Items.ENCHANTED_BOOK)) {
            ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(
                    held.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
            stored.set(holder, level);
            held.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
            return success(source, "Applied " + name + " " + level + ".");
        }
        if (!holder.value().isSupportedItem(held)) {
            return fail(source, name + " cannot be applied to that item.");
        }
        held.enchant(holder, level);
        return success(source, "Applied " + name + " " + level + ".");
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }

    private static int success(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }
}
