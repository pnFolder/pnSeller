package ru.privatenull.pnseller.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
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
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The click-to-sell shop: category tabs, a page of products and navigation, placed wherever the seller's layout
 * says. Texts come from gui.yml; the schematic comes from {@code sellers/<id>.yml}.
 */
public final class ShopMenu {

    private final PnSellerPlugin plugin;
    private final MenuKit kit;

    public ShopMenu(PnSellerPlugin plugin, MenuKit kit) {
        this.plugin = plugin;
        this.kit = kit;
    }

    public void open(Player player, Seller seller, String categoryId) {
        Texts gui = plugin.getGui();
        List<SellerCategory> visible = kit.categoriesOf(seller, player);
        if (visible.isEmpty()) {
            player.sendMessage(plugin.getMessages().text("no-categories"));
            plugin.playSound(player, "error");
            return;
        }
        SellerHolder holder = new SellerHolder(SellerHolder.Kind.SHOP);
        holder.sellerId = seller.id();
        Inventory inventory = Bukkit.createInventory(holder, seller.layout().size(),
                ColorUtil.component(seller.title()));
        holder.bind(inventory);
        SellerCategory selected = categoryId == null ? null : plugin.getRegistry().category(categoryId);
        if (selected == null || !visible.contains(selected)) selected = visible.get(0);
        holder.categoryId = selected.id();
        int tabs = Math.max(1, seller.layout().slots(Layout.TAB).size());
        holder.categoryPage = Math.max(0, visible.indexOf(selected) / tabs);
        render(holder, player);
        plugin.openGui(player, inventory);
        plugin.playSound(player, "open");
    }

    private Seller sellerOf(SellerHolder holder) {
        return plugin.getSellers().get(holder.sellerId);
    }

    public void render(SellerHolder holder, Player player) {
        Seller seller = sellerOf(holder);
        SellerCategory category = plugin.getRegistry().category(holder.categoryId);
        List<SellerCategory> visible = seller == null ? List.of() : kit.categoriesOf(seller, player);
        if (seller == null || visible.isEmpty() || category == null || !visible.contains(category)) {
            player.closeInventory();
            return;
        }
        holder.clear();
        holder.signature = signature(player, holder);
        Layout layout = seller.layout();

        renderTabs(holder, layout, player, visible, category);
        renderProducts(holder, layout, player, category);
        renderPaging(holder, layout, player, category);
        renderSell(holder, layout, seller, visible, category);
        kit.commonButtons(holder, seller, player, () -> render(holder, player));
        kit.decor(holder, seller);
    }

    // ------------------------------------------------------------------ tabs

    private void renderTabs(SellerHolder holder, Layout layout, Player player, List<SellerCategory> visible, SellerCategory selected) {
        Texts gui = plugin.getGui();
        List<Integer> tabSlots = layout.slots(Layout.TAB);
        if (tabSlots.isEmpty()) return;
        int perPage = tabSlots.size();
        int pages = Math.max(1, (visible.size() + perPage - 1) / perPage);
        holder.categoryPage = Math.min(Math.max(0, holder.categoryPage), pages - 1);
        int first = holder.categoryPage * perPage;
        // A short row of tabs is centred inside its slots.
        int shown = Math.min(perPage, visible.size() - first);
        int offset = visible.size() <= perPage && isOneRow(tabSlots) ? (perPage - shown) / 2 : 0;

        for (int i = 0; i < shown; i++) {
            SellerCategory category = visible.get(first + i);
            boolean current = category.id().equals(selected.id());
            List<String> lore = new ArrayList<>(category.lore());
            lore.addAll(gui.lines(current ? "shop.category.selected-lore" : "shop.category.lore",
                    "products", String.valueOf(category.products().size())));
            ItemStack icon = Icons.decorate(category.icon(), category.displayName(), lore);
            if (plugin.getSells().isLocked(player, category)) {
                List<String> locked = new ArrayList<>(category.lore());
                locked.add("");
                locked.add(" &#FF8A8A\u26BF Откроется на уровне: &f" + levelName(category.minLevel()));
                locked.add(" &#69747E Ваш уровень: &f" + plugin.getProgression().level(player.getUniqueId()).name());
                icon = Icons.item(Material.BARRIER, category.displayName(), locked);
            }
            if (current) icon = Icons.glow(icon);
            holder.set(tabSlots.get(i + offset), icon, (who, click) -> {
                if (current) return;
                holder.categoryId = category.id();
                holder.page = 0;
                plugin.playSound(who, "click");
                render(holder, who);
            });
        }
        if (pages > 1) {
            for (int slot : layout.slots(Layout.TAB_PREV)) {
                if (holder.categoryPage > 0) {
                    holder.set(slot, withAmount(navItem("shop.nav.prev-categories", SellerDesign.BACK,
                            "page", String.valueOf(holder.categoryPage), "pages", String.valueOf(pages)),
                            holder.categoryPage), (who, click) -> {
                        holder.categoryPage = click.isShiftClick() ? 0 : holder.categoryPage - 1;
                        plugin.playSound(who, "click");
                        render(holder, who);
                    });
                }
            }
            for (int slot : layout.slots(Layout.TAB_NEXT)) {
                if (holder.categoryPage < pages - 1) {
                    holder.set(slot, withAmount(navItem("shop.nav.next-categories", SellerDesign.NEXT,
                            "page", String.valueOf(holder.categoryPage + 2), "pages", String.valueOf(pages)),
                            holder.categoryPage + 2), (who, click) -> {
                        holder.categoryPage = click.isShiftClick() ? pages - 1 : holder.categoryPage + 1;
                        plugin.playSound(who, "click");
                        render(holder, who);
                    });
                }
            }
        }
    }

    private static boolean isOneRow(List<Integer> slots) {
        return slots.get(0) / 9 == slots.get(slots.size() - 1) / 9;
    }

    // ------------------------------------------------------------------ products

    private record Entry(SellerCategory category, SellerProduct product) {
    }

    private String levelName(int number) {
        var levels = plugin.getProgression().levels();
        return levels.get(Math.max(0, Math.min(levels.size() - 1, number - 1))).name();
    }

    /** What the product slots list: the open tab, or for hot and inventory shelves a pick from every category. */
    private List<Entry> entries(Seller seller, Player player, SellerCategory selected) {
        List<Entry> result = new ArrayList<>();
        Seller.Shelf shelf = seller == null ? Seller.Shelf.AUTO : seller.shelf();
        if (shelf == Seller.Shelf.AUTO || shelf == Seller.Shelf.MANUAL) {
            for (SellerProduct product : enabled(selected)) result.add(new Entry(selected, product));
            return result;
        }
        for (SellerCategory category : kit.categoriesOf(seller, player)) {
            if (plugin.getSells().isLocked(player, category)) continue;
            for (SellerProduct product : enabled(category)) {
                if (shelf == Seller.Shelf.HOT && !plugin.getProgression().isInDemand(SellService.key(category, product))) continue;
                if (shelf == Seller.Shelf.INVENTORY && plugin.getSells().count(player, product) <= 0) continue;
                result.add(new Entry(category, product));
            }
        }
        if (shelf == Seller.Shelf.MARKET) {
            result.sort((a, b) -> Double.compare(quote(b), quote(a)));
        }
        if (shelf == Seller.Shelf.INVENTORY) {
            result.sort((a, b) -> Double.compare(plugin.getSells().estimate(player, b.category(), b.product()),
                    plugin.getSells().estimate(player, a.category(), a.product())));
        }
        return result;
    }

    /** How well a product pays right now compared with its base price: market factor times demand. */
    private double quote(Entry entry) {
        String key = SellService.key(entry.category(), entry.product());
        return plugin.getMarket().factor(key) * plugin.getProgression().demandFactor(key) * entry.product().price();
    }

    private ItemStack lockIcon(Player player, SellerCategory category) {
        var levels = plugin.getProgression().levels();
        var next = plugin.getProgression().nextLevel(player.getUniqueId());
        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add(" &#C2CBD3Откроется на уровне: &f" + levelName(category.minLevel()));
        lore.add(" &#C2CBD3Ваш уровень: &f" + plugin.getProgression().level(player.getUniqueId()).name());
        if (next != null) lore.add(" &#69747E Следующий уровень: " + next.name() + " (продано " + next.sold() + ")");
        lore.add("");
        lore.add(" &#69747E Продавайте больше, чтобы открыть");
        return Icons.item(Material.BARRIER, "&#FF8A8AКатегория закрыта", lore);
    }

    private List<SellerProduct> enabled(SellerCategory category) {
        List<SellerProduct> products = new ArrayList<>();
        for (SellerProduct product : category.products()) if (product.enabled()) products.add(product);
        return products;
    }

    private void renderProducts(SellerHolder holder, Layout layout, Player player, SellerCategory category) {
        Texts gui = plugin.getGui();
        Seller seller = sellerOf(holder);
        if (seller != null && seller.manual()) {
            renderPinned(holder, seller, player);
            return;
        }
        List<Integer> slots = layout.slots(Layout.PRODUCT);
        if (slots.isEmpty()) return;
        Seller.Shelf shelf = seller == null ? Seller.Shelf.AUTO : seller.shelf();
        if (shelf == Seller.Shelf.AUTO && plugin.getSells().isLocked(player, category)) {
            holder.set(slots.get(slots.size() / 2), lockIcon(player, category));
            return;
        }
        List<Entry> products = entries(seller, player, category);
        int pages = Math.max(1, (products.size() + slots.size() - 1) / slots.size());
        holder.page = Math.min(Math.max(0, holder.page), pages - 1);
        if (products.isEmpty()) {
            Material icon = shelf == Seller.Shelf.AUTO ? Material.BARRIER : shelf == Seller.Shelf.HOT ? Material.CLOCK : Material.CHEST;
            String name = shelf == Seller.Shelf.HOT ? "&#FFB347Сейчас нет акций" : shelf == Seller.Shelf.INVENTORY ? "&#FFB347Нечего продавать"
                    : gui.raw("shop.empty.name");
            List<String> lore = shelf == Seller.Shelf.HOT ? List.of("", " &#69747E Товары в повышенном спросе появятся", " &#69747E здесь, когда спрос сменится")
                    : shelf == Seller.Shelf.INVENTORY ? List.of("", " &#69747E В вашем инвентаре нет предметов,", " &#69747E которые покупает скупщик")
                    : gui.lines("shop.empty.lore");
            holder.set(slots.get(slots.size() / 2), Icons.item(icon, name, lore));
            return;
        }
        int first = holder.page * slots.size();
        for (int i = 0; i < Math.min(slots.size(), products.size() - first); i++) {
            Entry entry = products.get(first + i);
            holder.set(slots.get(i), productIcon(player, entry.category(), entry.product()),
                    (who, click) -> sellClick(holder, who, entry.category(), entry.product(), click));
        }
    }

    /** Showcase: every pinned product stands in its own slot, whatever category it comes from. */
    private void renderPinned(SellerHolder holder, Seller seller, Player player) {
        for (var pin : seller.pins().entrySet()) {
            String[] parts = pin.getValue().split("/", 2);
            SellerCategory owner = plugin.getRegistry().category(parts[0]);
            SellerProduct product = owner == null ? null : owner.product(parts[1]);
            if (product == null || !product.enabled() || seller.layout().at(pin.getKey()) != Layout.PRODUCT) continue;
            if (!kit.categoriesOf(seller, player).contains(owner)) continue;
            holder.set(pin.getKey(), productIcon(player, owner, product),
                    (who, click) -> sellClick(holder, who, owner, product, click));
        }
    }

    private void renderPaging(SellerHolder holder, Layout layout, Player player, SellerCategory category) {
        int perPage = Math.max(1, layout.slots(Layout.PRODUCT).size());
        int pages = Math.max(1, (entries(sellerOf(holder), player, category).size() + perPage - 1) / perPage);
        if (holder.page > 0) {
            for (int slot : layout.slots(Layout.PREV)) {
                holder.set(slot, withAmount(navItem("shop.nav.prev", SellerDesign.BACK, "page", String.valueOf(holder.page),
                        "pages", String.valueOf(pages)), holder.page), (who, click) -> {
                    holder.page = click.isShiftClick() ? 0 : holder.page - 1;
                    plugin.playSound(who, "click");
                    render(holder, who);
                });
            }
        }
        if (holder.page < pages - 1) {
            for (int slot : layout.slots(Layout.NEXT)) {
                holder.set(slot, withAmount(navItem("shop.nav.next", SellerDesign.NEXT, "page", String.valueOf(holder.page + 2),
                        "pages", String.valueOf(pages)), holder.page + 2), (who, click) -> {
                    holder.page = click.isShiftClick() ? pages - 1 : holder.page + 1;
                    plugin.playSound(who, "click");
                    render(holder, who);
                });
            }
        }
    }

    private void renderSell(SellerHolder holder, Layout layout, Seller seller, List<SellerCategory> visible,
                            SellerCategory category) {
        Texts gui = plugin.getGui();
        for (int slot : layout.slots(Layout.SELL_CATEGORY)) {
            holder.set(slot, Icons.head(SellerDesign.PURCHASE, gui.raw("shop.sell-category.name"),
                    gui.lines("shop.sell-category.lore", "category", ColorUtil.colorize(category.displayName()))
                            .toArray(String[]::new)), (who, click) -> sellMany(holder, who, List.of(category)));
        }
        for (int slot : layout.slots(Layout.SELL_ALL)) {
            holder.set(slot, Icons.head(SellerDesign.REWARD_COINS, gui.raw("shop.sell-all.name"),
                    gui.lines("shop.sell-all.lore").toArray(String[]::new)), (who, click) -> sellMany(holder, who, visible));
        }
    }

    private static ItemStack withAmount(ItemStack item, int amount) {
        item.setAmount(Math.max(1, Math.min(64, amount)));
        return item;
    }

    private ItemStack navItem(String path, String texture, String... vars) {
        Texts gui = plugin.getGui();
        return Icons.head(texture, gui.fill(gui.raw(path + ".name"), vars), gui.lines(path + ".lore", vars).toArray(String[]::new));
    }

    private ItemStack productIcon(Player player, SellerCategory category, SellerProduct product) {
        Texts gui = plugin.getGui();
        SellService sells = plugin.getSells();
        String key = SellService.key(category, product);
        double multiplier = sells.multiplier(player);
        boolean demand = plugin.getProgression().isInDemand(key);
        double unit = product.price() * plugin.getProgression().demandFactor(key);
        int have = sells.count(player, product);
        int left = sells.remainingToday(player, category, product);
        double estimate = sells.estimate(player, category, product);
        String[] vars = {
                "price", plugin.formatMoney(product.currency(), unit * multiplier),
                "base_price", plugin.formatMoney(product.currency(), product.price()),
                "have", String.valueOf(have),
                "total", plugin.formatMoney(product.currency(), estimate),
                "multiplier", MenuKit.multiplierText(multiplier),
                "demand_multiplier", MenuKit.multiplierText(plugin.getConfig().getDouble("demand.multiplier", 1.5)),
                "limit", String.valueOf(product.dailyLimit()),
                "left", left == Integer.MAX_VALUE ? "∞" : String.valueOf(left),
                "limit_bar", limitBar(left, product.dailyLimit()),
                "item", plugin.itemName(product.item()),
                "left_click", amountText("left"),
                "right_click", amountText("right"),
                "shift_left_click", amountText("shift-left"),
                "shift_right_click", amountText("shift-right")
        };
        List<String> lore = new ArrayList<>(gui.lines("shop.product.lore", vars));
        if (product.serverLimit() > 0) {
            int serverLeft = plugin.getLimits().productLeft(key, product.serverLimit());
            lore.add(serverLeft > 0 ? " &#C2CBD3Осталось на весь сервер сегодня: &f" + serverLeft + "&#69747E/" + product.serverLimit()
                    : " &#FF8A8AНа сегодня сервер уже сдал всё, лимит исчерпан");
        }
        if (plugin.getMarket().enabled()) {
            double factor = plugin.getMarket().factor(key);
            long minutes = plugin.getMarket().minutesToRecover(key);
            String arrow = factor < 0.995 ? "&#FF8A8A\u25BC" : "&#7DDC8F\u25AC";
            lore.add(" &#C2CBD3Курс рынка: " + arrow + " &f" + Math.round(factor * 100.0) + "%"
                    + (minutes > 0 ? " &#69747E(восстановится за ~" + (minutes >= 60 ? minutes / 60 + " ч" : minutes + " мин") + ")" : ""));
        }
        if (demand) lore.addAll(gui.lines("shop.product.demand", vars));
        if (multiplier > 1.0) lore.addAll(gui.lines("shop.product.multiplier", vars));
        if (product.hasDailyLimit()) lore.addAll(gui.lines("shop.product.limit", vars));
        if (have <= 0) lore.addAll(gui.lines("shop.product.nothing", vars));
        else if (left <= 0) lore.addAll(gui.lines("shop.product.limit-reached", vars));
        else lore.addAll(gui.lines("shop.product.sell", vars));
        ItemStack icon = Icons.withExtraLore(product.item(), lore);
        return demand ? Icons.glow(icon) : icon;
    }

    /** Ten segments, the green ones show how much of today's limit is still free. */
    static String limitBar(int left, int limit) {
        if (limit <= 0 || left == Integer.MAX_VALUE) return "";
        return MenuKit.bar((double) Math.min(left, limit) / limit);
    }

    // ------------------------------------------------------------------ selling

    private void sellClick(SellerHolder holder, Player player, SellerCategory category, SellerProduct product,
                           ClickType click) {
        String key = switch (click) {
            case LEFT -> "left";
            case RIGHT -> "right";
            case SHIFT_LEFT -> "shift-left";
            case SHIFT_RIGHT -> "shift-right";
            default -> null;
        };
        if (key == null || !clickAllowed(player, "sell")) return;
        SellService.Result result = plugin.getSells().sell(player, category, product, clickAmount(key),
                ItemSource.ofPlayer(player), sellerOf(holder));
        kit.announce(player, category, result, product.item());
        render(holder, player);
    }

    private void sellMany(SellerHolder holder, Player player, List<SellerCategory> categories) {
        if (!clickAllowed(player, "sell-all")) return;
        kit.announce(player, plugin.getSells().sellAll(player, categories, ItemSource.ofPlayer(player), sellerOf(holder)));
        render(holder, player);
    }

    /** Ignores clicks during the open animation and clicks that come faster than the configured cooldown. */
    private boolean clickAllowed(Player player, String key) {
        if (plugin.isGuiAnimating(player)) return false;
        long millis = plugin.getConfig().getLong("selling.click-cooldown-ms", 150L);
        return plugin.acquireCooldown(player, "pnseller:" + key, millis);
    }

    /** Redraws the shop of every player who has it open, but only when something on screen would change. */
    public void refreshOpen() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            var top = player.getOpenInventory().getTopInventory();
            if (!(top.getHolder() instanceof SellerHolder holder) || holder.kind() != SellerHolder.Kind.SHOP) continue;
            if (plugin.isGuiAnimating(player)) continue;
            if (signature(player, holder) == holder.signature) continue;
            render(holder, player);
        }
    }

    /** Hash of everything the product icons depend on: counts, limits, multiplier, demand and page. */
    private long signature(Player player, SellerHolder holder) {
        SellerCategory category = plugin.getRegistry().category(holder.categoryId);
        if (category == null) return 0L;
        SellService sells = plugin.getSells();
        long hash = Double.hashCode(sells.multiplier(player));
        hash = hash * 31 + holder.page;
        hash = hash * 31 + plugin.getProgression().demandKeys().hashCode();
        hash = hash * 31 + (plugin.getStats().autoSell(player.getUniqueId()) ? 1 : 0);
        Seller seller = sellerOf(holder);
        List<SellerCategory> scope = seller == null || seller.shelf() == Seller.Shelf.AUTO || seller.shelf() == Seller.Shelf.MANUAL
                ? List.of(category) : kit.categoriesOf(seller, player);
        hash = hash * 31 + plugin.getProgression().levelNumber(player.getUniqueId());
        hash = hash * 31 + Double.hashCode(plugin.getLimits().budgetLeft(seller));
        for (SellerCategory owner : scope) {
            for (SellerProduct product : owner.products()) {
                if (!product.enabled()) continue;
                hash = hash * 31 + sells.count(player, product);
                hash = hash * 31 + sells.remainingToday(player, owner, product);
                hash = hash * 31 + plugin.getLimits().productLeft(SellService.key(owner, product), product.serverLimit());
                hash = hash * 31 + Math.round(plugin.getMarket().factor(SellService.key(owner, product)) * 100.0);
            }
        }
        return hash;
    }

    /** Items sold by a click type; a negative number stands for everything the player has. */
    private int clickAmount(String key) {
        String value = plugin.getConfig().getString("selling.click-amounts." + key, "1");
        if (value == null) return 1;
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.equals("all")) return -1;
        try {
            return Math.max(1, Integer.parseInt(normalized));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private String amountText(String key) {
        int amount = clickAmount(key);
        return amount < 0 ? plugin.getGui().raw("shop.all-word") : String.valueOf(amount);
    }
}
