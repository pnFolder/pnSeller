package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.model.MatchMode;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.seller.Layout;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.support.item.ItemFactory;

import java.util.List;

/**
 * Showcase editor: the menu as the players see it. Click a product slot to select it, then click an item in your own
 * inventory and that product is pinned there (it is created with the default price if no category has it yet).
 */
final class Showcase {

    private static final int ROWS_SHOWN = 5;

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;

    Showcase(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
    }

    void open(Player player, String sellerId) {
        if (plugin.getSellers().get(sellerId) == null) {
            studio.home().open(player, 0);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Витрина · " + sellerId);
        holder.sellerId = sellerId;
        holder.signature = 0;
        render(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void render(SellerHolder holder, Player player) {
        Seller seller = plugin.getSellers().get(holder.sellerId);
        if (seller == null) {
            studio.home().open(player, 0);
            return;
        }
        holder.clear();
        Layout layout = seller.layout();
        int maxOffset = Math.max(0, layout.rows() - ROWS_SHOWN);
        holder.page = Math.min(Math.max(0, holder.page), maxOffset);
        int selected = (int) holder.signature - 1;
        for (int slot = 0; slot < ROWS_SHOWN * 9; slot++) {
            int cell = slot + holder.page * 9;
            if (cell >= layout.size()) {
                holder.set(slot, kit.filler());
                continue;
            }
            char key = layout.at(cell);
            if (key == Layout.PRODUCT) {
                holder.set(slot, slotItem(seller, cell, cell == selected), (who, click) -> cellClick(holder, who, seller, cell, click));
            } else {
                Seller.Decor decor = seller.decor(key);
                holder.set(slot, decor != null ? decor.item() : Icons.filler(Material.GRAY_STAINED_GLASS_PANE));
            }
        }
        String id = seller.id();
        holder.set(46, kit.tile(SellerDesign.GUIDE, "Как пользоваться витриной",
                EditorKit.text("1. Кликните по слоту товара", "2. Кликните предметом в своём инвентаре", "ПКМ по слоту - открепить"),
                EditorKit.params("Закреплено", seller.pins().size() + " из " + layout.slots(Layout.PRODUCT).size())));
        if (maxOffset > 0) {
            holder.set(49, kit.tile(SellerDesign.ARROW_RIGHT, "Прокрутка", EditorKit.text("Другая часть меню"), new String[0][],
                    Icons.click("ЛКМ", "Переключить")), (who, click) -> {
                holder.page = holder.page == 0 ? maxOffset : 0;
                kit.click(who);
                render(holder, who);
            });
        }
        holder.set(47, kit.tile(SellerDesign.CROSS, "Открепить всё", EditorKit.text("Очистить витрину"), new String[0][],
                Icons.click("ЛКМ", "Очистить")), (who, click) -> {
            plugin.getSellers().edit(id, yaml -> yaml.set("pins", null));
            holder.signature = 0;
            kit.click(who);
            plugin.getMenus().shop().refreshOpen();
            render(holder, who);
        });
        holder.set(51, kit.tile(SellerDesign.EYE, "Посмотреть как игрок", EditorKit.text("Откроет витрину"), new String[0][],
                Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            plugin.getMenus().openSeller(who, id, null);
        });
        kit.navigation(holder, "Назад", who -> studio.workbench().open(who, id), "Витрина · " + id,
                "Предмет из инвентаря = товар в выбранном слоте");
        holder.fillEmpty(kit.filler(), 45, 53);
        holder.onBottomClick((who, item) -> pin(holder, who, seller, selected, item));
    }

    private ItemStack slotItem(Seller seller, int cell, boolean selected) {
        String pin = seller.pins().get(cell);
        SellerProduct product = pin == null ? null : productOf(pin);
        ItemStack icon;
        if (product == null) {
            icon = Icons.item(Material.LIME_STAINED_GLASS_PANE, Icons.ACCENT + "Пустой слот " + cell,
                    EditorKit.lore(EditorKit.text("Сюда можно закрепить товар"), new String[0][],
                            Icons.click("ЛКМ", "Выбрать слот"), Icons.click("Предмет", "Закрепить выбранным предметом")));
        } else {
            SellerCategory owner = plugin.getRegistry().category(pin.split("/", 2)[0]);
            icon = Icons.withExtraLore(product.item(), Icons.colorize(EditorKit.lore(EditorKit.text(),
                    EditorKit.params("Товар", pin, "Цена", plugin.formatMoney(product.currency(), product.price())),
                    Icons.click("ЛКМ", "Выбрать слот"), Icons.click("ПКМ", "Открепить"),
                    Icons.click("Shift + ЛКМ", owner == null ? "-" : "Настроить товар"))));
        }
        return selected ? Icons.glow(icon) : icon;
    }

    private SellerProduct productOf(String pin) {
        String[] parts = pin.split("/", 2);
        SellerCategory category = plugin.getRegistry().category(parts[0]);
        return category == null || parts.length < 2 ? null : category.product(parts[1]);
    }

    private void cellClick(SellerHolder holder, Player player, Seller seller, int cell, ClickType click) {
        switch (click) {
            case LEFT -> {
                holder.signature = cell + 1;
                kit.click(player);
                render(holder, player);
            }
            case RIGHT -> {
                plugin.getSellers().edit(seller.id(), yaml -> yaml.set("pins." + cell, null));
                plugin.getMenus().shop().refreshOpen();
                render(holder, player);
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                String pin = seller.pins().get(cell);
                if (pin == null) return;
                String[] parts = pin.split("/", 2);
                kit.click(player);
                studio.catalog().openProduct(player, parts[0], parts[1]);
            }
            default -> {
            }
        }
    }

    private void pin(SellerHolder holder, Player player, Seller seller, int selected, ItemStack item) {
        if (!ItemFactory.isRealItem(item)) return;
        if (seller.layout().at(selected) != Layout.PRODUCT && selected >= 0) {
            kit.fail(player, "&cЭтот слот больше не товарный: выберите другой.");
            return;
        }
        if (selected < 0) {
            kit.fail(player, "&cСначала кликните по слоту товара на витрине.");
            return;
        }
        String reference = findOrCreate(player, seller, item);
        if (reference == null) return;
        plugin.getSellers().edit(seller.id(), yaml -> yaml.set("pins." + selected, reference));
        plugin.getMenus().shop().refreshOpen();
        kit.ok(player);
        render(holder, player);
    }

    /** The {@code category/product} that sells this kind of item; made in the first allowed category when none does. */
    private String findOrCreate(Player player, Seller seller, ItemStack item) {
        List<SellerCategory> pool = seller.categories().isEmpty() ? plugin.getRegistry().all()
                : seller.categories().stream().map(c -> plugin.getRegistry().category(c)).filter(c -> c != null).toList();
        for (SellerCategory category : pool) {
            for (SellerProduct product : category.products()) {
                if (!product.enabled()) continue;
                if (product.match() == MatchMode.MATERIAL ? product.item().getType() == item.getType() : product.item().isSimilar(item)) {
                    return category.id() + "/" + product.id();
                }
            }
        }
        if (pool.isEmpty()) {
            kit.fail(player, "&cНет категорий, куда добавить товар. Создайте категорию в студии.");
            return null;
        }
        SellerCategory target = pool.get(0);
        ItemMeta meta = item.getItemMeta();
        boolean custom = meta != null && (meta.hasDisplayName() || meta.hasLore() || meta.hasEnchants());
        SellerProduct product = new SellerProduct(target.freeProductId(item.getType().name()), item);
        product.setMatch(custom ? MatchMode.EXACT : MatchMode.MATERIAL);
        product.setPrice(plugin.getConfig().getDouble("selling.default-price", 1.0));
        product.setCurrency(plugin.getConfig().getString("selling.default-currency", "vault"));
        target.add(product);
        if (!plugin.getRegistry().save(target)) {
            kit.fail(player, "&cНе удалось сохранить товар.");
            return null;
        }
        kit.say(player, "&aТовар создан в категории &f" + target.id() + "&a по цене по умолчанию. Цену задайте в «Категории и товары».");
        return target.id() + "/" + product.id();
    }
}
