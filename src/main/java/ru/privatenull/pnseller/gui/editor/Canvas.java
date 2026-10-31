package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The canvas: the seller's real menu, five rows at a time. Click a slot and pick what lives there from a clear list of
 * buttons; or take a brush (a button, or any item from your own inventory) and paint many slots at once. Every stroke
 * is saved at once, and the whole look can be kept as your own schematic.
 */
final class Canvas {

    private static final int GROUP_SHOP = 0;
    private static final int GROUP_SELL = 1;
    private static final int GROUP_PLAYER = 2;
    private static final int GROUP_SYSTEM = 3;
    private static final String[] GROUPS = {"Магазин", "Продажа", "Игроку", "Служебное"};

    /** A role a cell can have: its character, how it looks, where it sits in the palette and which seller types use it. */
    private record Role(char key, String head, String name, String note, int group, SellerType... types) {
        boolean usedBy(SellerType type) {
            for (SellerType candidate : types) if (candidate == type) return true;
            return false;
        }
    }

    private static final SellerType[] ALL = SellerType.values();
    private static final List<Role> ROLES = List.of(
            new Role(Layout.TAB, SellerDesign.NAME_TAG, "Вкладка категории", "Сюда встают вкладки по порядку", GROUP_SHOP, SellerType.SHOP),
            new Role(Layout.PRODUCT, SellerDesign.CHEST, "Товар", "Страница товаров заполняет эти слоты", GROUP_SHOP, SellerType.SHOP),
            new Role(Layout.PREV, SellerDesign.ARROW_LEFT, "Страница назад", "Появляется, если страниц больше одной", GROUP_SHOP, SellerType.SHOP),
            new Role(Layout.NEXT, SellerDesign.ARROW_RIGHT, "Страница вперёд", "Появляется, если страниц больше одной", GROUP_SHOP, SellerType.SHOP),
            new Role(Layout.TAB_PREV, SellerDesign.ARROW_LEFT, "Вкладки назад", "Листает вкладки, если их много", GROUP_SHOP, SellerType.SHOP),
            new Role(Layout.TAB_NEXT, SellerDesign.ARROW_RIGHT, "Вкладки вперёд", "Листает вкладки, если их много", GROUP_SHOP, SellerType.SHOP),
            new Role(Layout.SELL_CATEGORY, SellerDesign.SHOP, "Продать категорию", "Продаёт всё из открытой вкладки", GROUP_SELL, SellerType.SHOP),
            new Role(Layout.SELL_ALL, SellerDesign.MONEY_BAG, "Продать всё", "Продаёт всё из всех вкладок", GROUP_SELL, SellerType.SHOP),
            new Role(Layout.DEPOSIT, SellerDesign.VAULT, "Слот для предметов", "Сюда игрок кладёт предметы", GROUP_SELL, SellerType.DEPOSIT),
            new Role(Layout.CONFIRM, SellerDesign.PLUS, "Кнопка продажи", "Продаёт всё, что лежит в меню", GROUP_SELL, SellerType.DEPOSIT),
            new Role(Layout.AUTO, SellerDesign.TOGGLE, "Авто-продажа", "Включает и выключает автопродажу", GROUP_SELL, ALL),
            new Role(Layout.INFO, SellerDesign.GUIDE, "Статистика", "Уровень, бустеры, множитель", GROUP_PLAYER, ALL),
            new Role(Layout.ORDERS, SellerDesign.TROPHY, "Задания", "Окно заданий: линии, прогресс, награды", GROUP_PLAYER, ALL),
            new Role(Layout.LINK, SellerDesign.EYE, "Кнопка скупщика", "Открывает другого скупщика", GROUP_PLAYER, SellerType.HUB),
            new Role(Layout.BACK, SellerDesign.ARROW_LEFT, "Назад в хаб", "Открывает главное меню скупщиков", GROUP_PLAYER, ALL),
            new Role(Layout.EDITOR, SellerDesign.LAYOUT, "Студия", "Только для админов", GROUP_SYSTEM, ALL),
            new Role(Layout.CLOSE, SellerDesign.CROSS, "Закрыть", "Закрывает меню", GROUP_SYSTEM, ALL));

    private static final String RESERVED = "TP<>[]SAIEXHDCRNQ";
    private static final String FREE_CHARS = "#*+=-~@$%&^!?:;,_/|0123456789abcdefghijklmnopqrstuvwxyz";
    private static final int ROWS_SHOWN = 5;
    private static final int[] GROUP_ROWS = {10, 19, 28, 37};

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;
    /** The brush each admin holds; no entry means "no brush: a click opens the list of buttons". */
    private final Map<UUID, Character> brushes = new ConcurrentHashMap<>();

    Canvas(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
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
        Character brush = brushes.get(player.getUniqueId());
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
            if (click == ClickType.RIGHT) {
                brushes.remove(who.getUniqueId());
                render(holder, who);
            } else {
                openPalette(who, id, -1);
            }
        });
        List<String> problems = problems(seller);
        ItemStack check = problems.isEmpty()
                ? kit.tile(SellerDesign.PLUS, "Схема в порядке", EditorKit.text("Всё, что нужно для работы окна, на месте"), new String[0][])
                : kit.tile(SellerDesign.CROSS, "Не хватает кнопок", problemLore(problems), new String[0][],
                Icons.click("ЛКМ", "Расставить недостающее"));
        holder.set(47, check, (who, click) -> {
            if (problems.isEmpty()) return;
            fix(who, seller);
            render(holder, who);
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
            holder.set(49, kit.tile(SellerDesign.GUIDE, "Как расставлять",
                    EditorKit.text("Кликните по слоту: откроется список кнопок.", "Выбрали - она встала в этот слот.",
                            "Много одинаковых: выберите кисть (значок слева)", "и красьте. Кисть можно взять и из инвентаря"),
                    new String[0][]));
        }
        holder.set(50, kit.tile(SellerDesign.FRAME, "Сохранить как свою схему",
                EditorKit.text("Запомнить это окно в галерее схем,", "чтобы создавать по нему новых скупщиков"),
                new String[0][], Icons.click("ЛКМ", "Сохранить")), (who, click) -> {
            kit.click(who);
            saveAsTemplate(who, id);
        });
        holder.set(51, kit.tile(SellerDesign.CROSS, "Очистить / сбросить",
                EditorKit.text("Очистить - все слоты станут пустыми.", "Сбросить - вернётся стандартная схема типа"),
                EditorKit.params("Тип", Studio.typeName(seller.type())),
                Icons.click("ЛКМ", "Очистить"), Icons.click("ПКМ", "Сбросить")), (who, click) -> {
            kit.click(who);
            boolean reset = click == ClickType.RIGHT;
            kit.confirm(who, (reset ? "Сбросить" : "Очистить") + " схему скупщика " + id + "?",
                    List.of(" " + Icons.DIM + "Откатить можно в верстаке"), () -> {
                        List<String> rows = new ArrayList<>();
                        if (reset) rows.addAll(SellerBook.patternOf(seller.type()));
                        else for (int i = 0; i < layout.rows(); i++) rows.add(" ".repeat(9));
                        savePattern(who, seller, rows);
                        open(who, id);
                    }, () -> open(who, id));
        });
        holder.set(52, kit.tile(SellerDesign.EYE, "Посмотреть как игрок",
                EditorKit.text("Откроет меню, как его видят игроки"), new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            plugin.getMenus().openSeller(who, id, null);
        });
        holder.set(53, Icons.head(SellerDesign.CROSS, Icons.BAD + "Закрыть", "", Icons.click("ЛКМ", "Закрыть меню")),
                (who, click) -> who.closeInventory());

        holder.onBottomClick((who, item) -> takeItem(holder, who, seller, item));
    }

    private ItemStack cellItem(Seller seller, char key, int slot, Character brush) {
        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add(" " + Icons.TEXT + "Слот " + Icons.VALUE + slot);
        lore.add("");
        lore.add(brush == null
                ? Icons.click("ЛКМ", "Выбрать, что здесь будет")
                : Icons.click("ЛКМ", "Поставить: " + describe(seller, brush)));
        lore.add(Icons.click("ПКМ", "Очистить слот"));
        lore.add(Icons.click("Shift + ЛКМ", "Взять кисть отсюда"));
        lore.add(Icons.click("Q", seller.decor(key) != null ? "Настроить кнопку" : "Список кнопок"));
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
            return Icons.head(role.head(), Icons.ACCENT + role.name(), full);
        }
        return Icons.item(Material.LIGHT_GRAY_STAINED_GLASS_PANE, Icons.DIM + "Пусто", lore);
    }

    private ItemStack brushItem(Seller seller, Character brush) {
        if (brush == null) {
            return kit.tile(SellerDesign.BRUSH, "Кисть не выбрана",
                    EditorKit.text("Сейчас клик по слоту открывает список,", "что в нём будет. Кисть нужна, чтобы", "красить много слотов подряд"),
                    new String[0][], Icons.click("ЛКМ", "Выбрать кисть"));
        }
        Role role = role(brush);
        Seller.Decor decor = seller.decor(brush);
        ItemStack base = decor != null ? decor.item() : role != null
                ? Icons.head(role.head(), "", List.of()) : new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        return Icons.decorate(base, Icons.ACCENT + "Кисть: " + Icons.VALUE + describe(seller, brush),
                EditorKit.lore(EditorKit.text("Клик по слоту ставит эту кнопку"), new String[0][],
                        Icons.click("ЛКМ", "Выбрать другую"), Icons.click("ПКМ", "Убрать кисть"),
                        Icons.click("Предмет", "Кликнуть предметом в инвентаре")));
    }

    private String describe(Seller seller, char key) {
        if (key == Layout.EMPTY) return "пусто";
        Role role = role(key);
        if (role != null) return role.name();
        return seller.decor(key) != null ? "своя кнопка '" + key + "'" : "'" + key + "'";
    }

    private void cellClick(SellerHolder holder, Player player, int cell, ClickType click) {
        Seller seller = plugin.getSellers().get(holder.sellerId);
        if (seller == null) return;
        Character brush = brushes.get(player.getUniqueId());
        switch (click) {
            case LEFT -> {
                if (brush == null) {
                    kit.click(player);
                    openPalette(player, seller.id(), cell);
                } else {
                    paint(seller, player, cell, brush);
                    render(holder, player);
                }
            }
            case RIGHT -> {
                paint(seller, player, cell, Layout.EMPTY);
                render(holder, player);
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                char taken = seller.layout().at(cell);
                if (taken == Layout.EMPTY) brushes.remove(player.getUniqueId());
                else brushes.put(player.getUniqueId(), taken);
                kit.click(player);
                render(holder, player);
            }
            case DROP, CONTROL_DROP -> {
                kit.click(player);
                char key = seller.layout().at(cell);
                if (seller.decor(key) != null) studio.decor().open(player, seller.id(), key);
                else openPalette(player, seller.id(), cell);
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
        char key = newDecor(player, seller, item);
        if (key != 0) brushes.put(player.getUniqueId(), key);
        render(holder, player);
    }

    /** Creates a custom button from an item; returns its character, or 0 when there is no room left. */
    private char newDecor(Player player, Seller seller, ItemStack item) {
        char key = freeChar(seller);
        if (key == 0) {
            kit.fail(player, "&cСлишком много своих кнопок: удалите ненужные.");
            return 0;
        }
        boolean saved = plugin.getSellers().edit(seller.id(), yaml -> {
            yaml.set("items." + key + ".material", item.getType().name());
            yaml.set("items." + key + ".name", " ");
        });
        if (!saved) return 0;
        kit.ok(player);
        return key;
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

    // ------------------------------------------------------------------ what is missing

    /** What the menu cannot work without, for the seller's type. */
    private static List<String> problems(Seller seller) {
        Layout layout = seller.layout();
        List<String> missing = new ArrayList<>();
        switch (seller.type()) {
            case SHOP -> {
                if (!layout.has(Layout.TAB)) missing.add("Нет вкладок категорий");
                if (!layout.has(Layout.PRODUCT)) missing.add("Нет слотов для товаров");
            }
            case DEPOSIT -> {
                if (!layout.has(Layout.DEPOSIT)) missing.add("Нет слотов для предметов");
                if (!layout.has(Layout.CONFIRM)) missing.add("Нет кнопки продажи");
            }
            case HUB -> {
                if (!layout.has(Layout.LINK)) missing.add("Нет кнопок скупщиков");
            }
        }
        return missing;
    }

    private static String[] problemLore(List<String> problems) {
        List<String> lines = new ArrayList<>();
        for (String problem : problems) lines.add("✘ " + problem);
        lines.add("");
        lines.add("Без этого окно не заработает");
        return lines.toArray(String[]::new);
    }

    /** Puts the missing essentials into empty slots: tabs on top, products in the middle, the rest at the bottom. */
    private void fix(Player player, Seller seller) {
        List<String> rows = seller.layout().toRows();
        Layout layout = seller.layout();
        int last = rows.size() - 1;
        int middleFrom = Math.min(1, last);
        int middleTo = Math.max(middleFrom, last - 1);
        if (seller.type() == SellerType.SHOP) {
            if (!layout.has(Layout.TAB)) fill(rows, 0, 0, Layout.TAB, 7);
            if (!layout.has(Layout.PRODUCT)) fill(rows, middleFrom, middleTo, Layout.PRODUCT, 54);
        } else if (seller.type() == SellerType.DEPOSIT) {
            if (!layout.has(Layout.DEPOSIT)) fill(rows, middleFrom, middleTo, Layout.DEPOSIT, 54);
            if (!layout.has(Layout.CONFIRM)) fill(rows, last, last, Layout.CONFIRM, 1);
        } else if (!layout.has(Layout.LINK)) {
            fill(rows, middleFrom, middleTo, Layout.LINK, 54);
        }
        if (savePattern(player, seller, rows)) kit.ok(player);
    }

    private static void fill(List<String> rows, int fromRow, int toRow, char key, int limit) {
        int placed = 0;
        for (int row = fromRow; row <= toRow && placed < limit; row++) {
            char[] line = rows.get(row).toCharArray();
            for (int column = 0; column < 9 && placed < limit; column++) {
                if (line[column] != Layout.EMPTY) continue;
                line[column] = key;
                placed++;
            }
            rows.set(row, new String(line));
        }
    }

    // ------------------------------------------------------------------ keep as your own schematic

    private void saveAsTemplate(Player player, String sellerId) {
        kit.ask(player, "Введите ID вашей схемы (a-z, 0-9, _ и -, до 32 символов)", text -> {
            String id = text.trim().toLowerCase(Locale.ROOT);
            YamlConfiguration yaml = plugin.getSellers().yamlOf(sellerId);
            if (!id.matches("[a-z0-9_-]{1,32}") || yaml == null) {
                kit.fail(player, "&cID недопустим.");
            } else if (plugin.getTemplates().get(id) != null) {
                kit.fail(player, "&cСхема с таким ID уже есть.");
            } else if (plugin.getTemplates().saveFrom(id, "&#F6E58D" + id, yaml)) {
                kit.ok(player);
                kit.say(player, "&aСхема &f" + id + "&a сохранена. Она в галерее схем, выберите её для нового скупщика.");
            } else {
                kit.fail(player, "&cНе удалось сохранить схему, подробности в консоли.");
            }
            open(player, sellerId);
        }, () -> open(player, sellerId));
    }

    // ------------------------------------------------------------------ the list of buttons

    /**
     * The list of everything a slot can be. With {@code targetCell >= 0} a click puts the button into that slot and
     * returns to the canvas; with {@code -1} a click takes it as the brush and a right click drops it into a free slot.
     */
    void openPalette(Player player, String sellerId, int targetCell) {
        Seller seller = plugin.getSellers().get(sellerId);
        if (seller == null) {
            studio.home().open(player, 0);
            return;
        }
        boolean target = targetCell >= 0;
        SellerHolder holder = kit.create(54, target ? "&0Что поставить в слот " + targetCell : "&0Кисть · выберите кнопку");
        holder.sellerId = sellerId;
        Layout layout = seller.layout();

        holder.set(4, kit.tile(SellerDesign.BRUSH, target ? "Что будет в слоте " + targetCell : "Выбрать кисть",
                EditorKit.text(target ? "Выберите кнопку - она встанет в слот." : "Кисть красит слоты по клику.",
                        "Своя кнопка: кликните предметом из инвентаря"), new String[0][]));
        for (int group = 0; group < GROUPS.length; group++) {
            holder.set(GROUP_ROWS[group] - 1, kit.section(GROUPS[group], "Роли слотов"));
        }
        int[] used = new int[GROUPS.length];
        holder.set(GROUP_ROWS[GROUP_SYSTEM] + 6, kit.tile(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "Пусто",
                EditorKit.text("Ничего не рисовать в слоте"), new String[0][],
                Icons.click("ЛКМ", target ? "Очистить слот" : "Выбрать кисть")), (who, click) -> {
            if (target) place(who, sellerId, targetCell, Layout.EMPTY);
            else pick(who, sellerId, Layout.EMPTY);
        });
        for (Role role : ROLES) {
            if (!role.usedBy(seller.type())) continue;
            int slot = GROUP_ROWS[role.group()] + used[role.group()]++;
            int count = layout.slots(role.key()).size();
            List<String> hints = new ArrayList<>();
            if (target) {
                hints.add(Icons.click("ЛКМ", "Поставить сюда"));
            } else {
                hints.add(Icons.click("ЛКМ", "Взять кисть"));
                hints.add(Icons.click("ПКМ", "Поставить в свободный слот"));
            }
            ItemStack item = Icons.head(role.head(), Icons.ACCENT + role.name(), EditorKit.lore(new String[]{role.note()},
                    EditorKit.params("На схеме", count > 0 ? count + " шт." : "нет"), hints.toArray(String[]::new)));
            holder.set(slot, count > 0 ? Icons.glow(item) : item, (who, click) -> {
                if (target) {
                    place(who, sellerId, targetCell, role.key());
                } else if (click == ClickType.RIGHT) {
                    placeFree(who, sellerId, role.key());
                } else {
                    pick(who, sellerId, role.key());
                }
            });
        }
        int slot = 46;
        for (char key : seller.decorKeys()) {
            if (slot >= 53) break;
            Seller.Decor decor = seller.decor(key);
            holder.set(slot++, Icons.withExtraLore(decor.item(), Icons.colorize(List.of("", Icons.ACCENT + "Своя кнопка '" + key + "'", "",
                    Icons.click("ЛКМ", target ? "Поставить сюда" : "Взять кисть"), Icons.click("ПКМ", "Настроить кнопку")))), (who, click) -> {
                if (click == ClickType.RIGHT) {
                    kit.click(who);
                    studio.decor().open(who, sellerId, key);
                } else if (target) {
                    place(who, sellerId, targetCell, key);
                } else {
                    pick(who, sellerId, key);
                }
            });
        }
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            Seller current = plugin.getSellers().get(sellerId);
            if (current == null) return;
            char key = newDecor(who, current, item);
            if (key == 0) return;
            if (target) {
                place(who, sellerId, targetCell, key);
            } else {
                brushes.put(who.getUniqueId(), key);
                studio.decor().open(who, sellerId, key);
            }
        });
        kit.navigation(holder, "К холсту", who -> open(who, sellerId), "Список кнопок", "Роли слотов и ваши кнопки");
        holder.fillEmpty(kit.filler(), 0, 53);
        plugin.openGui(player, holder.getInventory());
    }

    private void pick(Player player, String sellerId, char key) {
        if (key == Layout.EMPTY) brushes.remove(player.getUniqueId());
        else brushes.put(player.getUniqueId(), key);
        kit.click(player);
        open(player, sellerId);
    }

    private void place(Player player, String sellerId, int cell, char key) {
        Seller seller = plugin.getSellers().get(sellerId);
        if (seller != null) paint(seller, player, cell, key);
        open(player, sellerId);
    }

    /** Drops a role into the first fitting free slot: tabs on the top row, products below it, the rest at the bottom. */
    private void placeFree(Player player, String sellerId, char key) {
        Seller seller = plugin.getSellers().get(sellerId);
        if (seller == null) return;
        int cell = freeCell(seller.layout(), key);
        if (cell < 0) {
            kit.fail(player, "&cСвободных слотов нет: очистите место или добавьте ряд.");
            openPalette(player, sellerId, -1);
            return;
        }
        paint(seller, player, cell, key);
        kit.say(player, "&aПоставлено в слот &f" + cell + "&a.");
        open(player, sellerId);
    }

    private static int freeCell(Layout layout, char key) {
        int rows = layout.rows();
        boolean top = key == Layout.TAB || key == Layout.TAB_PREV || key == Layout.TAB_NEXT;
        boolean middle = key == Layout.PRODUCT || key == Layout.DEPOSIT || key == Layout.LINK;
        for (int step = 0; step < rows; step++) {
            int row = top ? step : middle ? (step + (rows > 1 ? 1 : 0)) % rows : rows - 1 - step;
            for (int column = 0; column < 9; column++) {
                int cell = row * 9 + column;
                if (layout.at(cell) == Layout.EMPTY) return cell;
            }
        }
        return -1;
    }
}
