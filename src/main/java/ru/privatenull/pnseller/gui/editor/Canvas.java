package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.seller.Layout;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.seller.SellerBook;
import ru.privatenull.pnseller.seller.SellerType;
import ru.privatenull.pnseller.support.item.ItemFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The canvas: the seller's real menu grid, five rows at a time, with a tool row underneath. Pick a brush (a role from
 * the palette, or any item from your own inventory) and click cells to paint. Every stroke is saved at once.
 */
final class Canvas {

    /** A role a cell can have: its character, how it looks on the canvas and which seller types use it. */
    private record Role(char key, Material icon, String name, String note, SellerType... types) {
        boolean usedBy(SellerType type) {
            for (SellerType candidate : types) if (candidate == type) return true;
            return false;
        }
    }

    private static final SellerType[] ALL = SellerType.values();
    private static final List<Role> ROLES = List.of(
            new Role(Layout.TAB, Material.NAME_TAG, "Вкладка категории", "Сюда встают вкладки по порядку", SellerType.SHOP),
            new Role(Layout.PRODUCT, Material.CHEST, "Товар", "Страница товаров заполняет эти слоты", SellerType.SHOP),
            new Role(Layout.PREV, Material.ARROW, "Страница назад", "Появляется, если страниц больше одной", SellerType.SHOP),
            new Role(Layout.NEXT, Material.ARROW, "Страница вперёд", "Появляется, если страниц больше одной", SellerType.SHOP),
            new Role(Layout.TAB_PREV, Material.SPECTRAL_ARROW, "Вкладки назад", "Листает вкладки, если их много", SellerType.SHOP),
            new Role(Layout.TAB_NEXT, Material.SPECTRAL_ARROW, "Вкладки вперёд", "Листает вкладки, если их много", SellerType.SHOP),
            new Role(Layout.SELL_CATEGORY, Material.EMERALD, "Продать категорию", "Продаёт всё из открытой вкладки", SellerType.SHOP),
            new Role(Layout.SELL_ALL, Material.GOLD_INGOT, "Продать всё", "Продаёт всё из всех вкладок", SellerType.SHOP),
            new Role(Layout.DEPOSIT, Material.HOPPER, "Слот для предметов", "Сюда игрок кладёт предметы", SellerType.DEPOSIT),
            new Role(Layout.CONFIRM, Material.LIME_CONCRETE, "Кнопка продажи", "Продаёт всё, что лежит в меню", SellerType.DEPOSIT),
            new Role(Layout.LINK, Material.ENDER_EYE, "Кнопка скупщика", "Открывает другого скупщика", SellerType.HUB),
            new Role(Layout.INFO, Material.BOOK, "Статистика", "Уровень, бустеры, множитель", ALL),
            new Role(Layout.ORDERS, Material.WRITABLE_BOOK, "Заказы", "Ежедневные заказы и наборы", ALL),
            new Role(Layout.AUTO, Material.REPEATER, "Авто-скупщик", "Включает и выключает автопродажу", ALL),
            new Role(Layout.EDITOR, Material.COMPARATOR, "Студия", "Только для админов", ALL),
            new Role(Layout.CLOSE, Material.BARRIER, "Закрыть", "Закрывает меню", ALL),
            new Role(Layout.BACK, Material.DARK_OAK_DOOR, "Назад в хаб", "Открывает главное меню скупщиков", ALL));

    private static final String RESERVED = "TP<>[]SAIEXHDCRN";
    private static final String FREE_CHARS = "#*+=-~@$%&^!?:;,_/|0123456789abcdefghijklmnopqrstuvwxyz";
    private static final int ROWS_SHOWN = 5;

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;
    private final Map<UUID, Character> brushes = new ConcurrentHashMap<>();

    Canvas(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
    }

    private char brush(Player player) {
        return brushes.getOrDefault(player.getUniqueId(), '#');
    }

    private static Role role(char key) {
        for (Role role : ROLES) if (role.key() == key) return role;
        return null;
    }

    // ------------------------------------------------------------------ canvas

    void open(Player player, String sellerId) {
        if (plugin.getSellers().get(sellerId) == null) {
            studio.home().open(player, 0);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Редактор окна · " + sellerId);
        holder.sellerId = sellerId;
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
        char brush = brush(player);
        for (int slot = 0; slot < ROWS_SHOWN * 9; slot++) {
            int cell = slot + holder.page * 9;
            if (cell >= layout.size()) {
                holder.set(slot, kit.filler());
                continue;
            }
            holder.set(slot, cellItem(seller, layout.at(cell), cell, brush), (who, click) -> cellClick(holder, who, cell, click));
        }

        String id = seller.id();
        holder.set(45, kit.back("Назад"), (who, click) -> {
            kit.click(who);
            studio.workbench().open(who, id);
        });
        holder.set(46, brushItem(seller, brush), (who, click) -> {
            kit.click(who);
            openPalette(who, id);
        });
        holder.set(47, kit.tile(SellerDesign.BRUSH, "Выбрать инструмент",
                EditorKit.text("Все роли слотов и ваши кнопки"), new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            openPalette(who, id);
        });
        holder.set(48, kit.tile(SellerDesign.GEAR, "Рядов: " + layout.rows(),
                EditorKit.text("Высота меню от 1 до 6 рядов"), new String[0][],
                Icons.click("ЛКМ", "Добавить ряд"), Icons.click("ПКМ", "Убрать последний ряд")), (who, click) -> {
            changeRows(who, seller, click == ClickType.RIGHT ? -1 : 1);
            render(holder, who);
        });
        if (maxOffset > 0) {
            holder.set(49, kit.tile(SellerDesign.ARROW_RIGHT, "Прокрутка", EditorKit.text("В меню шесть рядов, показано пять"),
                    EditorKit.params("Сверху ряд", String.valueOf(holder.page + 1)), Icons.click("ЛКМ", "Другая часть меню")), (who, click) -> {
                holder.page = holder.page == 0 ? maxOffset : 0;
                kit.click(who);
                render(holder, who);
            });
        } else {
            holder.set(49, kit.tile(SellerDesign.GUIDE, "Как рисовать",
                    EditorKit.text("Кликните по предмету в своём инвентаре -", "он станет кистью (кнопкой или украшением).",
                            "Потом кликайте по слотам меню"), new String[0][]));
        }
        holder.set(50, kit.tile(SellerDesign.CROSS, "Очистить всё",
                EditorKit.text("Сделать все слоты пустыми"), new String[0][], Icons.click("ЛКМ", "Очистить")), (who, click) ->
                kit.confirm(who, "Очистить схему скупщика " + id + "?", List.of(" " + Icons.DIM + "Откатить можно в верстаке"), () -> {
                    List<String> rows = new ArrayList<>();
                    for (int i = 0; i < layout.rows(); i++) rows.add(" ".repeat(9));
                    savePattern(who, seller, rows);
                    open(who, id);
                }, () -> open(who, id)));
        holder.set(51, kit.tile(SellerDesign.CROSS, "Сбросить схему",
                EditorKit.text("Вернуть стандартную схему типа"), EditorKit.params("Тип", Studio.typeName(seller.type())),
                Icons.click("ЛКМ", "Сбросить")), (who, click) -> {
            if (savePattern(who, seller, SellerBook.patternOf(seller.type()))) kit.ok(who);
            render(holder, who);
        });
        holder.set(52, kit.tile(SellerDesign.EYE, "Посмотреть как игрок",
                EditorKit.text("Откроет меню, как его видят игроки"), new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            plugin.getMenus().openSeller(who, id, null);
        });
        holder.set(53, Icons.head(SellerDesign.CROSS, Icons.ACCENT + "Закрыть", "", Icons.click("ЛКМ", "Закрыть меню")),
                (who, click) -> who.closeInventory());

        holder.onBottomClick((who, item) -> takeItem(holder, who, seller, item));
    }

    private ItemStack cellItem(Seller seller, char key, int slot, char brush) {
        List<String> hints = List.of("",
                Icons.click("ЛКМ", "Поставить: " + describe(seller, brush)),
                Icons.click("ПКМ", "Очистить слот"),
                Icons.click("Shift + ЛКМ", "Взять кисть отсюда"),
                Icons.click("Q", "Выбрать инструмент"));
        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add(" " + Icons.TEXT + "Слот " + Icons.VALUE + slot + Icons.DIM + " · символ " + Icons.VALUE + "'" + key + "'");
        lore.addAll(hints);
        Seller.Decor decor = seller.decor(key);
        if (decor != null) {
            List<String> extra = new ArrayList<>(lore);
            extra.add(1, " " + Icons.ACCENT + "Своя кнопка / украшение");
            return Icons.withExtraLore(decor.item(), Icons.colorize(extra));
        }
        Role role = role(key);
        if (role != null) {
            List<String> full = new ArrayList<>(List.of("", " " + Icons.DIM + role.note()));
            full.addAll(lore);
            return Icons.item(role.icon(), Icons.ACCENT + role.name(), full);
        }
        return Icons.item(Material.LIGHT_GRAY_STAINED_GLASS_PANE, Icons.DIM + "Пусто", lore);
    }

    private ItemStack brushItem(Seller seller, char brush) {
        Role role = role(brush);
        Seller.Decor decor = seller.decor(brush);
        ItemStack base = decor != null ? decor.item() : new ItemStack(role != null ? role.icon() : Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        return Icons.decorate(base, Icons.ACCENT + "Сейчас ставим: " + Icons.VALUE + describe(seller, brush),
                EditorKit.lore(EditorKit.text("Этим красятся слоты по клику"), new String[0][],
                        Icons.click("ЛКМ", "Выбрать другую"), Icons.click("Предмет", "Кликнуть предметом в инвентаре")));
    }

    private String describe(Seller seller, char key) {
        if (key == Layout.EMPTY) return "пусто";
        Role role = role(key);
        if (role != null) return role.name();
        return seller.decor(key) != null ? "кнопка '" + key + "'" : "'" + key + "'";
    }

    private void cellClick(SellerHolder holder, Player player, int cell, ClickType click) {
        Seller seller = plugin.getSellers().get(holder.sellerId);
        if (seller == null) return;
        switch (click) {
            case LEFT -> {
                paint(seller, player, cell, brush(player));
                render(holder, player);
            }
            case RIGHT -> {
                paint(seller, player, cell, Layout.EMPTY);
                render(holder, player);
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                brushes.put(player.getUniqueId(), seller.layout().at(cell));
                kit.click(player);
                render(holder, player);
            }
            case DROP, CONTROL_DROP -> {
                Seller.Decor decor = seller.decor(seller.layout().at(cell));
                if (decor != null) {
                    kit.click(player);
                    studio.decor().open(player, seller.id(), seller.layout().at(cell));
                } else {
                    kit.click(player);
                    openPalette(player, seller.id());
                }
            }
            default -> {
            }
        }
    }

    private void paint(Seller seller, Player player, int cell, char key) {
        List<String> rows = seller.layout().toRows();
        char[] line = rows.get(cell / 9).toCharArray();
        line[cell % 9] = key;
        rows.set(cell / 9, new String(line));
        if (savePattern(player, seller, rows)) kit.click(player);
    }

    /** An item clicked in the player's own inventory becomes the brush: a button made of exactly that item. */
    private void takeItem(SellerHolder holder, Player player, Seller seller, ItemStack item) {
        if (!ItemFactory.isRealItem(item)) return;
        for (char key : seller.decorKeys()) {
            if (seller.decor(key).item().getType() == item.getType()) {
                brushes.put(player.getUniqueId(), key);
                kit.click(player);
                render(holder, player);
                return;
            }
        }
        char key = freeChar(seller);
        if (key == 0) {
            kit.fail(player, "&cСлишком много своих кнопок: удалите ненужные в палитре.");
            return;
        }
        boolean saved = plugin.getSellers().edit(seller.id(), yaml -> {
            yaml.set("items." + key + ".material", item.getType().name());
            yaml.set("items." + key + ".name", " ");
        });
        if (saved) {
            brushes.put(player.getUniqueId(), key);
            kit.ok(player);
        }
        render(holder, player);
    }

    private static char freeChar(Seller seller) {
        for (char candidate : FREE_CHARS.toCharArray()) {
            if (RESERVED.indexOf(candidate) < 0 && seller.decor(candidate) == null) return candidate;
        }
        return 0;
    }

    private boolean savePattern(Player player, Seller seller, List<String> rows) {
        boolean saved = plugin.getSellers().edit(seller.id(), yaml -> {
            yaml.set("layout.pattern", rows);
            org.bukkit.configuration.ConfigurationSection pins = yaml.getConfigurationSection("pins");
            if (pins == null) return;
            for (String key : pins.getKeys(false)) {
                try {
                    int cell = Integer.parseInt(key);
                    int row = cell / 9;
                    if (row >= rows.size() || rows.get(row).charAt(cell % 9) != Layout.PRODUCT) pins.set(key, null);
                } catch (NumberFormatException broken) {
                    pins.set(key, null);
                }
            }
        });
        if (!saved) kit.fail(player, "&cНе удалось сохранить схему, подробности в консоли.");
        else plugin.getMenus().shop().refreshOpen();
        return saved;
    }

    private void changeRows(Player player, Seller seller, int delta) {
        List<String> rows = seller.layout().toRows();
        if (delta > 0) {
            if (rows.size() >= 6) {
                kit.fail(player, "&cВ меню не может быть больше шести рядов.");
                return;
            }
            rows.add(" ".repeat(9));
        } else {
            if (rows.size() <= 1) {
                kit.fail(player, "&cНужен хотя бы один ряд.");
                return;
            }
            rows.remove(rows.size() - 1);
        }
        savePattern(player, seller, rows);
    }

    // ------------------------------------------------------------------ palette

    void openPalette(Player player, String sellerId) {
        Seller seller = plugin.getSellers().get(sellerId);
        if (seller == null) {
            studio.home().open(player, 0);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Палитра · " + sellerId);
        holder.sellerId = sellerId;
        int slot = 10;
        holder.set(slot++, kit.tile(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "Пусто", EditorKit.text("Ничего не рисовать в слоте"),
                new String[0][], Icons.click("ЛКМ", "Выбрать кисть")), (who, click) -> pick(who, sellerId, Layout.EMPTY));
        for (Role role : ROLES) {
            if (!role.usedBy(seller.type())) continue;
            if (slot % 9 == 8) slot += 2;
            if (slot >= 36) break;
            holder.set(slot++, kit.tile(role.icon(), role.name(), EditorKit.text(role.note()),
                    EditorKit.params("Символ", "'" + role.key() + "'"), Icons.click("ЛКМ", "Выбрать кисть")),
                    (who, click) -> pick(who, sellerId, role.key()));
        }
        slot = 37;
        for (char key : seller.decorKeys()) {
            if (slot >= 45) break;
            Seller.Decor decor = seller.decor(key);
            holder.set(slot++, Icons.withExtraLore(decor.item(), Icons.colorize(List.of("", Icons.ACCENT + "Своя кнопка '" + key + "'", "",
                    Icons.click("ЛКМ", "Выбрать кисть"), Icons.click("ПКМ", "Настроить кнопку")))), (who, click) -> {
                if (click == ClickType.RIGHT) {
                    kit.click(who);
                    studio.decor().open(who, sellerId, key);
                } else {
                    pick(who, sellerId, key);
                }
            });
        }
        holder.set(4, kit.tile(SellerDesign.BRUSH, "Выбрать инструмент",
                EditorKit.text("Выберите кисть, потом красьте слоты на холсте.", "Своя кнопка: кликните предметом из инвентаря"),
                new String[0][]));
        holder.set(46, kit.tile(SellerDesign.PLUS, "Своя кнопка из руки",
                EditorKit.text("Или кликните по любому предмету", "в своём инвентаре"), new String[0][]));
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            Seller current = plugin.getSellers().get(sellerId);
            if (current == null) return;
            char key = freeChar(current);
            if (key == 0) {
                kit.fail(who, "&cСлишком много своих кнопок.");
                return;
            }
            plugin.getSellers().edit(sellerId, yaml -> {
                yaml.set("items." + key + ".material", item.getType().name());
                yaml.set("items." + key + ".name", " ");
            });
            brushes.put(who.getUniqueId(), key);
            studio.decor().open(who, sellerId, key);
        });
        kit.navigation(holder, "К холсту", who -> open(who, sellerId), "Выбрать инструмент", "Роли слотов и ваши кнопки");
        holder.fillEmpty(kit.filler(), 0, 53);
        plugin.openGui(player, holder.getInventory());
    }

    private void pick(Player player, String sellerId, char key) {
        brushes.put(player.getUniqueId(), key);
        kit.click(player);
        open(player, sellerId);
    }
}
