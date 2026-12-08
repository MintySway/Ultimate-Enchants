package fi.MintySway.ultimateEnchants;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

public final class EnchantCommand implements CommandExecutor, BasicCommand {
    private final UltimateEnchants plugin;
    private final CustomEnchantments enchants;

    // Small admin command wrapper for testing enchants in-game and reloading the config.
    public EnchantCommand(UltimateEnchants plugin, CustomEnchantments enchants) {
        this.plugin = plugin;
        this.enchants = enchants;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        handle(sender, args);
        return true;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        handle(source.getSender(), args);
    }

    @Override
    public boolean canUse(CommandSender sender) {
        return sender.isOp() || sender.hasPermission("ultimateenchants.admin");
    }

    @Override
    public String permission() {
        return "ultimateenchants.admin";
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        if (args.length <= 1) {
            return List.of("enchant", "book", "list", "reload");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("enchant") || args[0].equalsIgnoreCase("book"))) {
            return enchants.all().stream().map(CustomEnchantments.Enchant::id).toList();
        }
        return List.of();
    }

    private void handle(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (!canUse(sender)) {
                sender.sendMessage(ChatColor.RED + "You don't have permission.");
                return;
            }
            plugin.reloadConfig();
            sender.sendMessage(ChatColor.GREEN + "Ultimate Enchants config reloaded.");
            return;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("list")) {
            sender.sendMessage(ChatColor.GOLD + "Custom enchants: " + ChatColor.YELLOW
                    + String.join(", ", enchants.all().stream().map(CustomEnchantments.Enchant::name).toList()));
            return;
        }
        if (args.length < 2 || !(args[0].equalsIgnoreCase("enchant") || args[0].equalsIgnoreCase("book"))) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /ue enchant <enchant> [level], /ue book <enchant> [level], /ue list, /ue reload");
            return;
        }
        if (!canUse(sender)) {
            sender.sendMessage(ChatColor.RED + "You don't have permission.");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by a player.");
            return;
        }

        int level = 1;
        int nameEnd = args.length;
        if (args.length > 2) {
            try {
                level = Integer.parseInt(args[args.length - 1]);
                nameEnd--;
            } catch (NumberFormatException ignored) {
                // The enchantment name may contain spaces.
            }
        }
        String enchantName = String.join(" ", Arrays.copyOfRange(args, 1, nameEnd));
        CustomEnchantments.Enchant enchant = enchants.get(enchantName);
        if (enchant == null) {
            sender.sendMessage(ChatColor.RED + "Unknown enchant. Use /ue list.");
            return;
        }
        if (level < 1 || level > enchant.maxLevel()) {
            sender.sendMessage(ChatColor.RED + "Level must be from 1 to " + enchant.maxLevel() + ".");
            return;
        }
        if (args[0].equalsIgnoreCase("book")) {
            ItemStack book = enchants.createBook(enchant, level);
            player.getInventory().addItem(book).values().forEach(leftover ->
                    player.getWorld().dropItemNaturally(player.getLocation(), leftover));
            sender.sendMessage(ChatColor.GREEN + "Gave you " + enchant.name() + " " + level + " book.");
            return;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.getType().isAir()) {
            sender.sendMessage(ChatColor.RED + "Hold the item you want to enchant.");
            return;
        }
        if (item.getType() == Material.BOOK) {
            if (item.getAmount() != 1) {
                sender.sendMessage(ChatColor.RED + "Hold a single book to convert it into an enchanted book.");
                return;
            }
            ItemStack book = enchants.createBook(enchant, level);
            player.getInventory().setItemInMainHand(book);
            sender.sendMessage(ChatColor.GREEN + "Applied " + enchant.name() + " " + level + " to an enchanted book.");
            return;
        }
        if (item.getType() != Material.ENCHANTED_BOOK && !enchants.compatible(enchant, item)) {
            sender.sendMessage(ChatColor.RED + enchant.name() + " cannot be applied to that item.");
            return;
        }
        enchants.apply(item, enchant, level);
        sender.sendMessage(ChatColor.GREEN + "Applied " + enchant.name() + " " + level + ".");
    }
}
