package ru.privatenull.pnseller.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;

/**
 * The one command. {@code /seller} opens the buyer for players; admins get the studio instead, where they choose
 * a schematic, lay the menu out and configure everything with clicks.
 */
public final class SellerCommand implements java.util.function.Consumer<CommandSender> {

    private final PnSellerPlugin plugin;

    public SellerCommand(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void accept(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.getMessages().text("only-player"));
            return;
        }
        if (!player.hasPermission("pnseller.use") && !player.hasPermission("pnseller.admin")) {
            player.sendMessage(plugin.getMessages().text("no-permission"));
            return;
        }
        if (player.hasPermission("pnseller.admin")) plugin.getMenus().openStudio(player);
        else plugin.getMenus().openSeller(player, null, null);
    }
}
