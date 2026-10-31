package ru.privatenull.pnseller.listener;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import ru.privatenull.pnseller.seller.Seller;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.SellerHolder;

import java.util.function.BiConsumer;
import java.util.logging.Level;

/** Routes inventory clicks to the slot actions of {@link SellerHolder} and chat lines to editor prompts. */
public final class MenuListener implements Listener {

    private final PnSellerPlugin plugin;

    public MenuListener(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof SellerHolder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (plugin.isGuiAnimating(player)) return;
        if (holder.kind() == SellerHolder.Kind.EDITOR && !player.hasPermission("pnseller.admin")) {
            player.closeInventory();
            return;
        }
        Inventory clicked = event.getClickedInventory();
        if (clicked == null) return;
        try {
            if (clicked == event.getInventory()) {
                SellerHolder.CursorAction cursorAction = holder.cursorAction(event.getRawSlot());
                if (cursorAction != null) {
                    ItemStack cursor = event.getCursor();
                    cursorAction.run(player, event.getRawSlot(), event.getClick(), cursor == null ? null : cursor.clone());
                    return;
                }
                SellerHolder.Action action = holder.action(event.getRawSlot());
                if (action != null) action.run(player, event.getClick());
            } else {
                ItemStack item = event.getCurrentItem();
                if (item == null) return;
                SellerHolder.BottomAction bottomAction = holder.bottomAction();
                BiConsumer<Player, ItemStack> handler = holder.bottomClick();
                if (bottomAction != null) bottomAction.run(player, event.getSlot(), event.getClick(), item.clone());
                else if (handler != null && (event.getClick() == org.bukkit.event.inventory.ClickType.LEFT
                        || event.getClick() == org.bukkit.event.inventory.ClickType.SHIFT_LEFT)) handler.accept(player, item.clone());
            }
        } catch (RuntimeException failure) {
            plugin.getLogger().log(Level.WARNING, "Ошибка в меню pnSeller", failure);
            plugin.reportError(failure, "menu-click");
            player.closeInventory();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof SellerHolder) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof SellerHolder holder)) return;
        Runnable handler = holder.closeHandler();
        if (handler == null) return;
        try {
            handler.run();
        } catch (RuntimeException failure) {
            plugin.getLogger().log(Level.WARNING, "Ошибка при закрытии меню pnSeller", failure);
            plugin.reportError(failure, "menu-close");
        }
    }

    @SuppressWarnings("deprecation")
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        if (!plugin.getMenus().hasPrompt(event.getPlayer().getUniqueId())) return;
        event.setCancelled(true);
        plugin.getMenus().answer(event.getPlayer(), event.getMessage());
    }

    /** Lets a seller claim its own commands (the {@code commands} list in sellers/<id>.yml), such as /buyer. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (message.length() < 2 || message.charAt(0) != '/') return;
        int space = message.indexOf(' ');
        String label = (space < 0 ? message.substring(1) : message.substring(1, space)).toLowerCase(java.util.Locale.ROOT);
        Seller seller = plugin.getSellers().byCommand(label);
        if (seller == null) {
            openQuests(event, label);
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!player.hasPermission("pnseller.use")) {
            player.sendMessage(plugin.getMessages().text("no-permission"));
            return;
        }
        plugin.getMenus().openSeller(player, seller.id(), null);
    }

    /** Lets the quest window and its lines claim their own commands (the {@code commands} lists in quests.yml). */
    private void openQuests(PlayerCommandPreprocessEvent event, String label) {
        var quests = plugin.getQuests();
        if (!quests.claims(label)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!player.hasPermission("pnseller.use")) {
            player.sendMessage(plugin.getMessages().text("no-permission"));
            return;
        }
        var line = quests.lineByCommand(label);
        if (line == null) plugin.getMenus().openQuests(player, null);
        else if (line.permission().isBlank() || player.hasPermission(line.permission())) plugin.getMenus().openQuestLine(player, line.id());
        else player.sendMessage(plugin.getMessages().text("no-permission"));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getMenus().forget(event.getPlayer().getUniqueId());
    }
}
