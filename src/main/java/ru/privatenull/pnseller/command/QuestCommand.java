package ru.privatenull.pnseller.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;

/** {@code /quest}: opens the quest window for any player; admins build quests from the studio behind /seller. */
public final class QuestCommand implements CommandExecutor {

    private final PnSellerPlugin plugin;

    public QuestCommand(PnSellerPlugin plugin) {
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
        plugin.getMenus().openQuests(player, null);
        return true;
    }
}
