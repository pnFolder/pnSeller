package ru.privatenull.pnseller.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;

/**
 * The one command. {@code /seller} opens the buyer for players; admins get the studio instead, where they choose
 * a schematic, lay the menu out and configure everything with clicks.
 */
public final class SellerCommand implements CommandExecutor {

    private final PnSellerPlugin plugin;

    public SellerCommand(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessages().text("only-player"));
            return true;
        }
        if (!player.hasPermission("pnseller.use") && !player.hasPermission("pnseller.admin")) {
            player.sendMessage(plugin.getMessages().text("no-permission"));
            return true;
        }
        if (player.hasPermission("pnseller.admin")) plugin.getMenus().openStudio(player);
        else plugin.getMenus().openSeller(player, null, null);
        return true;
    }
}
