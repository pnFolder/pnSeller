package ru.privatenull.pnseller.gui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.seller.Layout;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;

/** A menu of buttons, one per seller, that opens the chosen seller. */
public final class HubMenu {

    private final PnSellerPlugin plugin;
    private final MenuKit kit;

    public HubMenu(PnSellerPlugin plugin, MenuKit kit) {
        this.plugin = plugin;
        this.kit = kit;
    }

    public void open(Player player, Seller hub) {
        SellerHolder holder = new SellerHolder(SellerHolder.Kind.HUB);
        holder.sellerId = hub.id();
        Inventory inventory = Bukkit.createInventory(holder, hub.layout().size(), ColorUtil.component(hub.title()));
        holder.bind(inventory);
        render(holder, player, hub);
        plugin.openGui(player, inventory);
        plugin.playSound(player, "open");
    }

    private void render(SellerHolder holder, Player player, Seller hub) {
        holder.clear();
        List<Integer> slots = hub.layout().slots(Layout.LINK);
        List<Seller> linked = plugin.getSellers().linked(hub);
        for (int i = 0; i < Math.min(slots.size(), linked.size()); i++) {
            Seller seller = linked.get(i);
            List<String> lore = new ArrayList<>(seller.iconLore());
            boolean allowed = seller.permission().isEmpty() || player.hasPermission(seller.permission());
            if (!allowed) lore.addAll(plugin.getGui().lines("hub.locked"));
            holder.set(slots.get(i), Icons.decorate(seller.icon(), seller.iconName(), lore), (who, click) -> {
                plugin.playSound(who, "click");
                plugin.getMenus().openSeller(who, seller.id(), null);
            });
        }
        kit.commonButtons(holder, hub, player, () -> render(holder, player, hub));
        kit.decor(holder, hub);
    }
}
