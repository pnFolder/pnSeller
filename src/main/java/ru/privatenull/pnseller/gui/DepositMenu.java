package ru.privatenull.pnseller.gui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.config.Texts;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.seller.Layout;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.shop.ItemSource;
import ru.privatenull.pnseller.shop.SellService;
import ru.privatenull.pnseller.support.item.ItemFactory;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The "put items in and press sell" buyer. The deposit slots ({@code D} in the layout) hold what the player has
 * placed; only items some product recognises are accepted, and everything left over is handed back on close.
 */
public final class DepositMenu {

    private final PnSellerPlugin plugin;
    private final MenuKit kit;

    public DepositMenu(PnSellerPlugin plugin, MenuKit kit) {
        this.plugin = plugin;
        this.kit = kit;
    }

    public void open(Player player, Seller seller) {
        if (kit.categoriesOf(seller, player).isEmpty()) {
            player.sendMessage(plugin.getMessages().text("no-categories"));
            plugin.playSound(player, "error");
            return;
        }
        SellerHolder holder = new SellerHolder(SellerHolder.Kind.DEPOSIT);
        holder.sellerId = seller.id();
        Inventory inventory = Bukkit.createInventory(holder, seller.layout().size(), ColorUtil.component(seller.title()));
        holder.bind(inventory);
        holder.onClose(() -> giveBack(holder, player));
        render(holder, player);
        plugin.openGui(player, inventory);
        plugin.playSound(player, "open");
    }

    private int[] depositSlots(Seller seller) {
        return seller.layout().slots(Layout.DEPOSIT).stream().mapToInt(Integer::intValue).toArray();
    }

    private void render(SellerHolder holder, Player player) {
        Seller seller = plugin.getSellers().get(holder.sellerId);
        if (seller == null) {
            player.closeInventory();
            return;
        }
        Texts gui = plugin.getGui();
        Layout layout = seller.layout();
        Set<Integer> deposit = new HashSet<>(layout.slots(Layout.DEPOSIT));
        holder.clearExcept(deposit);
        List<SellerCategory> categories = kit.categoriesOf(seller, player);
        ItemSource source = ItemSource.ofSlots(holder.getInventory(), depositSlots(seller));

        for (int slot : deposit) {
            holder.onCursorClick(slot, (who, index, click, cursor) -> slotClick(holder, who, seller, index, click, cursor));
        }
        holder.onBottomAction((who, slot, click, item) -> deposit(holder, who, seller, slot, item));

        Map<String, Double> estimate = plugin.getSells().estimateAll(player, categories, source);
        StringBuilder total = new StringBuilder();
        estimate.forEach((currency, value) -> {
            if (total.length() > 0) total.append("&7, ");
            total.append(plugin.formatMoney(currency, value));
        });
        for (int slot : layout.slots(Layout.CONFIRM)) {
            holder.set(slot, Icons.head(SellerDesign.PURCHASE, gui.raw("deposit.confirm.name"),
                    gui.lines("deposit.confirm.lore", "total", total.length() == 0 ? "0" : total.toString())
                            .toArray(String[]::new)), (who, click) -> confirm(holder, who, seller, categories));
        }
        kit.commonButtons(holder, seller, player, () -> render(holder, player));
        kit.decor(holder, seller);
    }

    /** Whether any product of the seller recognises the stack. */
    private boolean sellable(Player player, Seller seller, ItemStack stack) {
        for (SellerCategory category : kit.categoriesOf(seller, player)) {
            if (ItemSource.find(category.products(), stack) != null) return true;
        }
        return false;
    }

    /** Puts the whole stack the player clicked in their inventory into the deposit slots. */
    private void deposit(SellerHolder holder, Player player, Seller seller, int slot, ItemStack clicked) {
        if (!ItemFactory.isRealItem(clicked)) return;
        if (!sellable(player, seller, clicked)) {
            player.sendMessage(plugin.getMessages().text("deposit-rejected"));
            plugin.playSound(player, "error");
            return;
        }
        ItemStack rest = place(holder, seller, clicked.clone());
        if (rest != null && rest.getAmount() == clicked.getAmount()) {
            player.sendMessage(plugin.getMessages().text("deposit-full"));
            plugin.playSound(player, "error");
            return;
        }
        player.getInventory().setItem(slot, rest);
        plugin.playSound(player, "click");
        render(holder, player);
    }

    /** Merges into matching stacks, then free deposit slots. Returns what did not fit, or {@code null} if all fit. */
    private ItemStack place(SellerHolder holder, Seller seller, ItemStack stack) {
        Inventory inventory = holder.getInventory();
        int[] slots = depositSlots(seller);
        for (int slot : slots) {
            ItemStack existing = inventory.getItem(slot);
            if (existing == null || !existing.isSimilar(stack)) continue;
            int room = existing.getMaxStackSize() - existing.getAmount();
            int moved = Math.min(room, stack.getAmount());
            if (moved <= 0) continue;
            existing.setAmount(existing.getAmount() + moved);
            inventory.setItem(slot, existing);
            stack.setAmount(stack.getAmount() - moved);
            if (stack.getAmount() <= 0) return null;
        }
        for (int slot : slots) {
            if (inventory.getItem(slot) != null) continue;
            inventory.setItem(slot, stack.clone());
            return null;
        }
        return stack;
    }

    /** A click on a deposit slot: take the item back, or drop the cursor item in. */
    private void slotClick(SellerHolder holder, Player player, Seller seller, int slot, ClickType click,
                           ItemStack cursor) {
        Inventory inventory = holder.getInventory();
        ItemStack existing = inventory.getItem(slot);
        if (ItemFactory.isRealItem(cursor)) {
            if (!sellable(player, seller, cursor)) {
                player.sendMessage(plugin.getMessages().text("deposit-rejected"));
                plugin.playSound(player, "error");
                return;
            }
            inventory.setItem(slot, cursor.clone());
            player.setItemOnCursor(ItemFactory.isRealItem(existing) ? existing : null);
        } else if (ItemFactory.isRealItem(existing)) {
            inventory.setItem(slot, null);
            hand(player, existing);
        } else {
            return;
        }
        plugin.playSound(player, "click");
        render(holder, player);
    }

    private void confirm(SellerHolder holder, Player player, Seller seller, List<SellerCategory> categories) {
        if (plugin.isGuiAnimating(player)
                || !plugin.acquireCooldown(player, "pnseller:deposit", plugin.getConfig().getLong("selling.click-cooldown-ms", 150L))) {
            return;
        }
        ItemSource source = ItemSource.ofSlots(holder.getInventory(), depositSlots(seller));
        SellService.Batch batch = plugin.getSells().sellAll(player, categories, source, seller);
        kit.announce(player, batch);
        render(holder, player);
    }

    /** Gives every item still in the deposit slots back to the player. */
    private void giveBack(SellerHolder holder, Player player) {
        Seller seller = plugin.getSellers().get(holder.sellerId);
        if (seller == null) return;
        Inventory inventory = holder.getInventory();
        List<ItemStack> leftovers = new ArrayList<>();
        for (int slot : depositSlots(seller)) {
            ItemStack stack = inventory.getItem(slot);
            if (ItemFactory.isRealItem(stack)) leftovers.add(stack);
            inventory.setItem(slot, null);
        }
        for (ItemStack stack : leftovers) hand(player, stack);
    }

    /** Puts a stack in the player's inventory; what does not fit is dropped at their feet instead of lost. */
    private void hand(Player player, ItemStack stack) {
        Map<Integer, ItemStack> rest = player.getInventory().addItem(stack);
        for (ItemStack left : rest.values()) player.getWorld().dropItemNaturally(player.getLocation(), left);
    }
}
