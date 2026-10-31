package ru.privatenull.pnseller.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.shop.Orders;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;

/** The player's daily orders and sets: what to sell today, how far along they are and what it pays. */
public final class OrdersMenu {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};

    private final PnSellerPlugin plugin;

    public OrdersMenu(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    /** Opens the window; {@code backTo} is the seller to return to, or {@code null} for no back button. */
    public void open(Player player, String backTo) {
        SellerHolder holder = new SellerHolder(SellerHolder.Kind.HUB);
        Inventory inventory = Bukkit.createInventory(holder, 54, ColorUtil.component("&0Заказы на сегодня"));
        holder.bind(inventory);
        holder.sellerId = backTo;
        render(holder, player);
        plugin.openGui(player, inventory);
    }

    private void render(SellerHolder holder, Player player) {
        Orders orders = plugin.getOrders();
        holder.clear();
        ItemStack filler = Icons.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < 54; slot++) holder.set(slot, filler);
        holder.set(4, Icons.head(SellerDesign.GUIDE, "&#F6E58DЗаказы на сегодня", "",
                " &#69747E Продавайте указанные товары в течение дня,",
                " &#69747E награда придёт сама, когда заказ выполнен.",
                " &#69747E Заказы обновляются в полночь."));
        List<Orders.Order> list = orders.all().stream().filter(orders::valid).toList();
        for (int i = 0; i < list.size() && i < SLOTS.length; i++) {
            holder.set(SLOTS[i], icon(player, list.get(i)));
        }
        if (list.isEmpty()) {
            holder.set(22, Icons.item(Material.BARRIER, "&#FFB347Сегодня заказов нет", "",
                    " &#69747E Администратор ещё не добавил заказы."));
        }
        if (holder.sellerId != null) {
            holder.set(45, Icons.head(SellerDesign.ARROW_LEFT, Icons.ACCENT + "Назад", "", Icons.click("ЛКМ", "Вернуться")),
                    (who, click) -> {
                        plugin.playSound(who, "click");
                        plugin.getMenus().openSeller(who, holder.sellerId, null);
                    });
        }
        holder.set(53, Icons.head(SellerDesign.CROSS, Icons.BAD + "Закрыть"), (who, click) -> who.closeInventory());
    }

    private ItemStack icon(Player player, Orders.Order order) {
        Orders orders = plugin.getOrders();
        boolean claimed = orders.claimed(player.getUniqueId(), order);
        boolean done = claimed || orders.complete(player.getUniqueId(), order);
        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add(" &#69747E " + (order.set() ? "Набор: сдайте всё из списка" : "Заказ на сегодня"));
        for (Orders.Need need : order.needs()) {
            SellerProduct product = orders.product(need);
            int have = claimed ? need.amount() : orders.progress(player.getUniqueId(), need);
            lore.add(" " + (have >= need.amount() ? "&#7DDC8F✔ " : "&#F6E58D▪ ") + "&f" + plugin.itemName(product.item())
                    + " &#69747E" + have + "/" + need.amount());
        }
        lore.add("");
        if (claimed) {
            lore.add(" &#7DDC8FВыполнено, награда получена");
        } else {
            if (order.bonus() > 1.0) lore.add(" &#69747E Бонус: &#EFF7B9×" + trim(order.bonus()) + " &#69747Eк выручке");
            if (order.money() > 0.0) lore.add(" &#69747E Премия: &#A7F3D0" + plugin.formatMoney(order.currency(), order.money()));
            double reward = orders.reward(player.getUniqueId(), order);
            lore.add(" &#69747E Сейчас к выплате: &#A7F3D0" + plugin.formatMoney(order.currency(), reward));
        }
        ItemStack item = Icons.item(order.icon(), (done ? "&#7DDC8F" : "&#F6E58D") + order.name(), lore);
        return done ? Icons.glow(item) : item;
    }

    private static String trim(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
