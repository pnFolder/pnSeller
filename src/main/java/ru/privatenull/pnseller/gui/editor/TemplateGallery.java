package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.seller.Layout;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.seller.Template;

import java.util.ArrayList;
import java.util.List;

/** The gallery of ready-made schematics: pick one for a new seller, or swap the look of an existing one. */
final class TemplateGallery {

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;

    TemplateGallery(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
    }

    /** {@code sellerId == null} creates a new seller from the chosen schematic; otherwise it re-dresses that seller. */
    void open(Player player, String sellerId) {
        SellerHolder holder = kit.create(54, sellerId == null ? "&0Новый скупщик · выбор схемы" : "&0Шаг 1 · Выберите вид окна");
        holder.sellerId = sellerId;
        render(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void render(SellerHolder holder, Player player) {
        holder.clear();
        List<Template> all = new ArrayList<>(List.of(blank(ru.privatenull.pnseller.seller.SellerType.SHOP),
                blank(ru.privatenull.pnseller.seller.SellerType.DEPOSIT)));
        for (Template candidate : plugin.getTemplates().all()) {
            if (candidate.type() != ru.privatenull.pnseller.seller.SellerType.HUB) all.add(candidate);
        }
        int pages = Math.max(1, (all.size() + StudioHome.GRID.length - 1) / StudioHome.GRID.length);
        holder.page = Math.min(Math.max(0, holder.page), pages - 1);
        int first = holder.page * StudioHome.GRID.length;
        String sellerId = holder.sellerId;

        holder.set(4, kit.tile(SellerDesign.LAYOUT, "Выберите вид окна",
                EditorKit.text("Выберите готовый вид окна. Ваши цены и товары", "НЕ пропадут. Кнопки потом можно переставить.", "", "&#7DDC8F▮ &7товар  &#5FD7FF▬ &7вкладка  &#FFB347▮ &7слот игрока  &#FFFFFF● &7кнопка"),
                EditorKit.params("Схем в галерее", String.valueOf(all.size()))));
        for (int i = first; i < Math.min(all.size(), first + StudioHome.GRID.length); i++) {
            Template template = all.get(i);
            holder.set(StudioHome.GRID[i - first], card(template, sellerId), (who, click) -> {
                kit.click(who);
                if (sellerId == null) create(who, template);
                else apply(who, sellerId, template);
            });
        }
        if (holder.page > 0) holder.set(18, kit.page(false, holder.page, pages), (who, click) -> {
            holder.page--;
            kit.click(who);
            render(holder, who);
        });
        if (holder.page < pages - 1) holder.set(26, kit.page(true, holder.page + 2, pages), (who, click) -> {
            holder.page++;
            kit.click(who);
            render(holder, who);
        });
        kit.navigation(holder, sellerId == null ? "Назад" : "Назад", who -> {
            if (sellerId == null) studio.home().open(who, 0);
            else studio.workbench().open(who, sellerId);
        }, "Схемы", "Свои схемы кладите в templates/");
        holder.fillEmpty(Icons.filler(Material.BLACK_STAINED_GLASS_PANE), 0, 53);
    }

    private static final String BLANK = "blank-";

    /** An empty canvas of the given kind: the admin draws the whole menu from nothing. */
    private static Template blank(ru.privatenull.pnseller.seller.SellerType type) {
        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        boolean shop = type == ru.privatenull.pnseller.seller.SellerType.SHOP;
        yaml.set("name", "&#FFFFFFПустой холст · " + (shop ? "магазин" : "положи и продай"));
        yaml.set("description", List.of("Чистое окно без единой кнопки.", "Вы расставляете всё сами и можете", "сохранить результат как свою схему."));
        yaml.set("play", shop ? "Как вы настроите: клик по товару" : "Как вы настроите: кладёт предметы и жмёт кнопку");
        yaml.set("icon", "PAINTING");
        yaml.set("type", type.name());
        yaml.set("layout.pattern", List.of(" ".repeat(9), " ".repeat(9), " ".repeat(9), " ".repeat(9), " ".repeat(9), " ".repeat(9)));
        return new Template(BLANK + type.name().toLowerCase(java.util.Locale.ROOT), yaml);
    }

    private ItemStack card(Template template, String sellerId) {
        Layout layout = template.layout();
        List<String> lore = new ArrayList<>();
        lore.add("");
        for (String line : template.description()) lore.add(" " + Icons.DIM + line);
        lore.add(" " + Icons.TEXT + "Как продаёт игрок:");
        lore.add(" " + Icons.VALUE + template.play());
        lore.add("");
        lore.add(" " + Icons.TEXT + "Так выглядит окно:");
        for (String row : layout.toRows()) lore.add(" " + preview(row));
        lore.add("");
        lore.add("");
        lore.add(Icons.click("ЛКМ", "Выбрать эту схему"));
        return Icons.item(template.icon(), template.name(), lore);
    }

    /** A small coloured picture of one pattern row: products green, tabs blue, slots orange, buttons white. */
    static String preview(String row) {
        StringBuilder out = new StringBuilder();
        for (char cell : row.toCharArray()) {
            out.append(switch (cell) {
                case Layout.PRODUCT -> "&#7DDC8F▮";
                case Layout.TAB -> "&#5FD7FF▬";
                case Layout.DEPOSIT -> "&#FFB347▮";
                case Layout.LINK -> "&#C79BFF◆";
                case Layout.EMPTY -> "&#3A4047·";
                case Layout.PREV, Layout.NEXT, Layout.TAB_PREV, Layout.TAB_NEXT, Layout.SELL_CATEGORY, Layout.SELL_ALL,
                     Layout.INFO, Layout.EDITOR, Layout.CLOSE, Layout.BACK, Layout.CONFIRM, Layout.AUTO -> "&#FFFFFF●";
                default -> "&#59626B▪";
            });
        }
        return out.toString();
    }

    private void create(Player player, Template template) {
        kit.ask(player, "Введите ID нового скупщика (a-z, 0-9, _ и -, до 32 символов)", text -> {
            String id = text.trim().toLowerCase(java.util.Locale.ROOT);
            if (!id.matches("[a-z0-9_-]{1,32}") || plugin.getSellers().get(id) != null) {
                kit.fail(player, "&cID недопустим или уже занят.");
                open(player, null);
                return;
            }
            if (plugin.getSellers().createFrom(id, template)) {
                kit.ok(player);
                kit.say(player, "&aСкупщик &f" + id + "&a создан из схемы «" + template.id() + "».");
                if (template.id().startsWith(BLANK)) studio.canvas().open(player, id);
                else studio.workbench().open(player, id);
            } else {
                kit.fail(player, "&cНе удалось создать скупщика, подробности в консоли.");
                studio.home().open(player, 0);
            }
        }, () -> open(player, null));
    }

    private void apply(Player player, String sellerId, Template template) {
        Seller seller = plugin.getSellers().get(sellerId);
        if (seller == null) {
            studio.home().open(player, 0);
            return;
        }
        List<String> details = new ArrayList<>();
        details.add(" " + Icons.TEXT + "Раскладка меню заменится схемой");
        details.add(" " + Icons.VALUE + template.id());
        details.add(" " + Icons.DIM + "Откатить можно кнопкой в верстаке");
        kit.confirm(player, "Сменить схему скупщика " + sellerId + "?", details, () -> {
            if (plugin.getSellers().applyTemplate(sellerId, template)) {
                kit.ok(player);
                kit.say(player, "&aСхема применена.");
            } else {
                kit.fail(player, "&cНе удалось применить схему.");
            }
            studio.workbench().open(player, sellerId);
        }, () -> open(player, sellerId));
    }
}
