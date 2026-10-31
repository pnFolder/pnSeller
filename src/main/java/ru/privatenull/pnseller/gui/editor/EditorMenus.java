package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.model.MatchMode;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.support.economy.EconomyService;
import ru.privatenull.pnseller.support.item.ItemFactory;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The in-game editor: categories, their settings, the product list and a single product. Everything an admin can
 * do without touching YAML. Texts of the editor live in code, texts for players live in gui.yml.
 */
public final class EditorMenus {

    private static final int PAGE_SIZE = 45;
    private static final int SLOT_PREV = 45;
    private static final int SLOT_BACK = 46;
    private static final int SLOT_NEXT = 53;
    private static final double[] PRICE_STEPS = {1.0, 10.0, 100.0};

    private final PnSellerPlugin plugin;
    private final Studio studio;

    public EditorMenus(PnSellerPlugin plugin, Studio studio) {
        this.plugin = plugin;
        this.studio = studio;
    }

    private void openHub(Player player) {
        studio.home().open(player, 0);
    }

    // ---------------------------------------------------------------- helpers

    private SellerHolder open(Player player, int size, String title, SellerHolder holder) {
        Inventory inventory = Bukkit.createInventory(holder, size, ColorUtil.component(title));
        holder.bind(inventory);
        return holder;
    }

    private void say(Player player, String text) {
        player.sendMessage(plugin.getMessages().text("editor-line", "text", text));
    }

    private void click(Player player) {
        plugin.playSound(player, "click");
    }

    private boolean save(Player player, SellerCategory category) {
        if (plugin.getRegistry().save(category)) return true;
        say(player, "&cНе удалось сохранить категорию &f" + category.id() + "&c, подробности в консоли.");
        plugin.playSound(player, "error");
        return false;
    }

    private ItemStack back(String label) {
        return Icons.head(SellerDesign.BACK, Icons.ACCENT + label, "", Icons.click("ЛКМ", "Вернуться"));
    }

    private static String onOff(boolean value) {
        return value ? "&aвключено" : "&cвыключено";
    }

    private static List<String> join(List<String> head, String... tail) {
        List<String> lines = new ArrayList<>(head);
        lines.addAll(List.of(tail));
        return lines;
    }

    private static Double parsePrice(String text) {
        try {
            double value = Double.parseDouble(text.replace(',', '.'));
            return Double.isFinite(value) && value >= 0.0 && value <= 1_000_000_000.0 ? value : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static String number(double value) {
        String text = String.format(Locale.US, "%.2f", value);
        return text.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ---------------------------------------------------------------- category list

    public void openCategories(Player player, int page) {
        SellerHolder holder = open(player, 54, "&0Редактор скупщика", new SellerHolder(SellerHolder.Kind.EDITOR));
        holder.page = page;
        renderCategories(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderCategories(SellerHolder holder, Player player) {
        holder.clear();
        List<SellerCategory> all = plugin.getRegistry().all();
        int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        holder.page = Math.min(Math.max(0, holder.page), pages - 1);
        int first = holder.page * PAGE_SIZE;
        for (int i = first; i < Math.min(all.size(), first + PAGE_SIZE); i++) {
            SellerCategory category = all.get(i);
            List<String> lore = new ArrayList<>(category.lore());
            lore.add("");
            lore.addAll(Icons.row("ID", category.id()));
            lore.addAll(Icons.row("Товаров", String.valueOf(category.products().size())));
            lore.addAll(Icons.row("Статус", onOff(category.enabled())));
            lore.addAll(Icons.row("Право", category.permission().isEmpty() ? "не нужно" : category.permission()));
            lore.add("");
            lore.add(Icons.click("ЛКМ", "Настроить"));
            lore.add(Icons.click("ПКМ", "Включить / выключить"));
            lore.add(Icons.click("Shift + ЛКМ", "Сдвинуть влево"));
            lore.add(Icons.click("Shift + ПКМ", "Сдвинуть вправо"));
            lore.add(Icons.click("Q", "Удалить"));
            holder.set(i - first, Icons.decorate(category.icon(), category.displayName(), lore),
                    (who, type) -> categoryClick(holder, who, category, type));
        }
        if (holder.page > 0) holder.set(SLOT_PREV, navPage("Назад", holder.page, pages), (who, type) -> {
            holder.page--;
            click(who);
            renderCategories(holder, who);
        });
        if (holder.page < pages - 1) holder.set(SLOT_NEXT, navPage("Вперёд", holder.page + 2, pages), (who, type) -> {
            holder.page++;
            click(who);
            renderCategories(holder, who);
        });
        holder.set(46, back("Назад"), (who, type) -> {
            click(who);
            openHub(who);
        });
        holder.set(48, Icons.head(SellerDesign.PURCHASE, Icons.ACCENT + "Новая категория", "",
                Icons.click("ЛКМ", "Создать"), ""), (who, type) -> createCategory(who));
        holder.set(49, Icons.head(SellerDesign.INFO, Icons.ACCENT + "Редактор скупщика", "",
                " " + Icons.TEXT + "Категорий: " + Icons.VALUE + all.size(),
                " " + Icons.TEXT + "Товаров: " + Icons.VALUE + plugin.getRegistry().productCount(), "",
                " " + Icons.DIM + "Изменения сохраняются сразу"));
        holder.set(50, Icons.head(SellerDesign.TOGGLE, Icons.ACCENT + "Перезагрузить с диска", "",
                " " + Icons.DIM + "Перечитать категории, config.yml,",
                " " + Icons.DIM + "messages.yml и gui.yml", "", Icons.click("ЛКМ", "Перезагрузить")), (who, type) -> {
            click(who);
            say(who, plugin.reloadAll() ? "&aВсё перезагружено." : "&cПерезагрузка не удалась, смотрите консоль.");
            renderCategories(holder, who);
        });
        holder.set(52, Icons.head(SellerDesign.MENU, Icons.ACCENT + "Посмотреть как игрок", "",
                " " + Icons.DIM + "Так его видят игроки", "", Icons.click("ЛКМ", "Открыть")), (who, type) -> {
            click(who);
            plugin.getMenus().openShop(who, null);
        });
        holder.fillEmpty(Icons.filler(Material.BLACK_STAINED_GLASS_PANE), 45, 53);
    }

    private ItemStack navPage(String name, int page, int pages) {
        return Icons.head(name.equals("Назад") ? SellerDesign.BACK : SellerDesign.NEXT, Icons.ACCENT + name,
                "", " " + Icons.TEXT + "Страница " + Icons.VALUE + page + Icons.DIM + "/" + pages);
    }

    private void categoryClick(SellerHolder holder, Player player, SellerCategory category, ClickType type) {
        switch (type) {
            case LEFT -> {
                click(player);
                openCategory(player, category.id());
            }
            case RIGHT -> {
                category.setEnabled(!category.enabled());
                if (save(player, category)) click(player);
                renderCategories(holder, player);
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                plugin.getRegistry().move(category.id(), type == ClickType.SHIFT_LEFT ? -1 : 1);
                click(player);
                renderCategories(holder, player);
            }
            case DROP, CONTROL_DROP -> confirm(player, "Удалить категорию " + category.displayName() + "?",
                    List.of(" " + Icons.TEXT + "Товаров будет удалено: " + Icons.VALUE + category.products().size(),
                            " " + Icons.BAD + "Файл категории удалится с диска"),
                    () -> {
                        if (plugin.getRegistry().delete(category.id())) say(player, "&aКатегория &f" + category.id() + "&a удалена.");
                        else say(player, "&cФайл категории не удалось удалить.");
                        openCategories(player, holder.page);
                    },
                    () -> openCategories(player, holder.page));
            default -> {
            }
        }
    }

    private void createCategory(Player player) {
        plugin.getMenus().ask(player, "Введите ID новой категории (a-z, 0-9, _ и -, до 32 символов)", text -> {
            String id = SellerCategory.normalizeId(text);
            if (!SellerCategory.isValidId(id)) {
                say(player, "&cНедопустимый ID. Разрешены a-z, 0-9, _ и -.");
                openCategories(player, 0);
                return;
            }
            SellerCategory created = plugin.getRegistry().create(id, "&f" + id, new ItemStack(Material.CHEST));
            if (created == null) {
                say(player, "&cКатегория &f" + id + "&c уже существует или файл не сохранён.");
                openCategories(player, 0);
                return;
            }
            say(player, "&aКатегория &f" + id + "&a создана.");
            openCategory(player, id);
        }, () -> openCategories(player, 0));
    }

    // ---------------------------------------------------------------- one category

    public void openCategory(Player player, String categoryId) {
        SellerCategory category = plugin.getRegistry().category(categoryId);
        if (category == null) {
            openCategories(player, 0);
            return;
        }
        SellerHolder holder = open(player, 54, "&0Категория · " + category.id(), new SellerHolder(SellerHolder.Kind.EDITOR));
        holder.categoryId = categoryId;
        renderCategory(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderCategory(SellerHolder holder, Player player) {
        SellerCategory category = plugin.getRegistry().category(holder.categoryId);
        if (category == null) {
            openCategories(player, 0);
            return;
        }
        holder.clear();
        holder.set(4, Icons.decorate(category.icon(), category.displayName(), join(category.lore(), "",
                " " + Icons.DIM + "Так выглядит вкладка")));

        holder.set(11, Icons.head(SellerDesign.TITLE, Icons.ACCENT + "Название", join(Icons.row("Сейчас", category.displayName()), "",
                Icons.click("ЛКМ", "Изменить")).toArray(String[]::new)), (who, type) -> {
            click(who);
            plugin.getMenus().ask(who, "Введите новое название (поддерживаются & и &#RRGGBB)", text -> {
                category.setDisplayName(text);
                save(who, category);
                openCategory(who, category.id());
            }, () -> openCategory(who, category.id()));
        });

        holder.set(13, Icons.decorate(category.icon(), Icons.ACCENT + "Иконка", List.of("",
                " " + Icons.TEXT + "Кликните по предмету в своём",
                " " + Icons.TEXT + "инвентаре, чтобы сделать его иконкой")));

        holder.set(15, Icons.head(SellerDesign.TOGGLE, Icons.ACCENT + "Видимость", join(Icons.row("Вкладка", onOff(category.enabled())), "",
                Icons.click("ЛКМ", "Переключить")).toArray(String[]::new)), (who, type) -> {
            category.setEnabled(!category.enabled());
            if (save(who, category)) click(who);
            renderCategory(holder, who);
        });

        holder.set(29, Icons.head(SellerDesign.DISABLED, Icons.ACCENT + "Право доступа", join(Icons.row("Сейчас",
                category.permission().isEmpty() ? "не нужно" : category.permission()), "",
                Icons.click("ЛКМ", "Изменить"), Icons.click("ПКМ", "Убрать")).toArray(String[]::new)), (who, type) -> {
            click(who);
            if (type == ClickType.RIGHT) {
                category.setPermission("");
                save(who, category);
                renderCategory(holder, who);
                return;
            }
            plugin.getMenus().ask(who, "Введите право, например pnseller.vip (без права вкладку видят все)", text -> {
                category.setPermission(text);
                save(who, category);
                openCategory(who, category.id());
            }, () -> openCategory(who, category.id()));
        });

        holder.set(31, Icons.head(SellerDesign.CONTENT, Icons.ACCENT + "Товары", join(Icons.row("Всего", String.valueOf(category.products().size())), "",
                Icons.click("ЛКМ", "Открыть список")).toArray(String[]::new)), (who, type) -> {
            click(who);
            openProducts(who, category.id(), 0);
        });

        List<String> lore = new ArrayList<>();
        lore.add("");
        if (category.lore().isEmpty()) lore.add(" " + Icons.DIM + "Описание пустое");
        else for (String line : category.lore()) lore.add(" " + line);
        lore.add("");
        lore.add(Icons.click("ЛКМ", "Добавить строку"));
        lore.add(Icons.click("ПКМ", "Убрать последнюю"));
        holder.set(33, Icons.head(SellerDesign.MENU, Icons.ACCENT + "Описание вкладки", lore.toArray(String[]::new)), (who, type) -> {
            click(who);
            if (type == ClickType.RIGHT) {
                List<String> next = new ArrayList<>(category.lore());
                if (!next.isEmpty()) next.remove(next.size() - 1);
                category.setLore(next);
                save(who, category);
                renderCategory(holder, who);
            } else if (type == ClickType.LEFT) {
                plugin.getMenus().ask(who, "Введите строку описания", text -> {
                    List<String> next = new ArrayList<>(category.lore());
                    next.add(text);
                    category.setLore(next);
                    save(who, category);
                    openCategory(who, category.id());
                }, () -> openCategory(who, category.id()));
            }
        });

        int levels = plugin.getProgression().levels().size();
        String gate = category.minLevel() <= 0 ? "любой уровень"
                : plugin.getProgression().levels().get(Math.min(levels, category.minLevel()) - 1).name() + " (№" + category.minLevel() + ")";
        holder.set(22, Icons.item(Material.EXPERIENCE_BOTTLE, "&#F6E58DНужен уровень игрока", EditorKit.lore(
                EditorKit.text("Категория откроется, когда игрок", "достигнет этого уровня. Остальные видят замок"),
                EditorKit.params("Сейчас", gate), Icons.click("ЛКМ", "Уровень выше"), Icons.click("ПКМ", "Уровень ниже"))), (who, type) -> {
            int next = category.minLevel() + (type == ClickType.RIGHT ? -1 : 1);
            category.setMinLevel(Math.max(0, Math.min(levels, next)));
            if (save(who, category)) click(who);
            renderCategory(holder, who);
        });
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            category.setIcon(item);
            if (save(who, category)) plugin.playSound(who, "sell");
            renderCategory(holder, who);
        });
        holder.set(SLOT_BACK, back("К списку категорий"), (who, type) -> {
            click(who);
            openCategories(who, 0);
        });
        holder.fillEmpty(Icons.filler(Material.BLACK_STAINED_GLASS_PANE), 0, 53);
    }

    // ---------------------------------------------------------------- product list

    public void openProducts(Player player, String categoryId, int page) {
        SellerCategory category = plugin.getRegistry().category(categoryId);
        if (category == null) {
            openCategories(player, 0);
            return;
        }
        SellerHolder holder = open(player, 54, "&0Товары · " + category.id(), new SellerHolder(SellerHolder.Kind.EDITOR));
        holder.categoryId = categoryId;
        holder.page = page;
        renderProducts(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderProducts(SellerHolder holder, Player player) {
        SellerCategory category = plugin.getRegistry().category(holder.categoryId);
        if (category == null) {
            openCategories(player, 0);
            return;
        }
        holder.clear();
        List<SellerProduct> products = category.products();
        int pages = Math.max(1, (products.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        holder.page = Math.min(Math.max(0, holder.page), pages - 1);
        int first = holder.page * PAGE_SIZE;
        for (int i = first; i < Math.min(products.size(), first + PAGE_SIZE); i++) {
            SellerProduct product = products.get(i);
            List<String> lore = new ArrayList<>();
            lore.add("");
            lore.addAll(Icons.row("Цена за 1 шт.", plugin.formatMoney(product.currency(), product.price())));
            lore.addAll(Icons.row("Сравнение", product.match() == MatchMode.MATERIAL ? "по материалу" : "точное совпадение"));
            lore.addAll(Icons.row("Статус", onOff(product.enabled())));
            lore.addAll(Icons.row("Лимит в день", product.hasDailyLimit() ? String.valueOf(product.dailyLimit()) : "нет"));
            lore.add("");
            lore.add(Icons.click("ЛКМ", "Настроить"));
            lore.add(Icons.click("ПКМ", "Включить / выключить"));
            lore.add(Icons.click("Shift + ЛКМ", "Сдвинуть назад"));
            lore.add(Icons.click("Shift + ПКМ", "Сдвинуть вперёд"));
            lore.add(Icons.click("Q", "Удалить"));
            holder.set(i - first, Icons.withExtraLore(product.item(), Icons.colorize(lore)),
                    (who, type) -> productListClick(holder, who, category, product, type));
        }
        if (holder.page > 0) holder.set(SLOT_PREV, navPage("Назад", holder.page, pages), (who, type) -> {
            holder.page--;
            click(who);
            renderProducts(holder, who);
        });
        if (holder.page < pages - 1) holder.set(SLOT_NEXT, navPage("Вперёд", holder.page + 2, pages), (who, type) -> {
            holder.page++;
            click(who);
            renderProducts(holder, who);
        });
        holder.set(SLOT_BACK, back("К категории"), (who, type) -> {
            click(who);
            openCategory(who, category.id());
        });
        holder.set(49, Icons.head(SellerDesign.PURCHASE, Icons.ACCENT + "Добавить товар", "",
                " " + Icons.TEXT + "Кликните по предмету в своём",
                " " + Icons.TEXT + "инвентаре, и он появится в списке", "",
                " " + Icons.DIM + "Цена по умолчанию: " + Icons.VALUE + number(plugin.getConfig().getDouble("selling.default-price", 1.0))));
        holder.onBottomClick((who, item) -> addProduct(holder, who, category, item));
        holder.fillEmpty(Icons.filler(Material.BLACK_STAINED_GLASS_PANE), 45, 53);
    }

    private void addProduct(SellerHolder holder, Player player, SellerCategory category, ItemStack item) {
        if (!ItemFactory.isRealItem(item)) return;
        ItemMeta meta = item.getItemMeta();
        boolean custom = meta != null && (meta.hasDisplayName() || meta.hasLore() || meta.hasEnchants());
        MatchMode mode = custom ? MatchMode.EXACT : MatchMode.MATERIAL;
        for (SellerProduct existing : category.products()) {
            boolean same = existing.match() == mode && (mode == MatchMode.MATERIAL
                    ? existing.item().getType() == item.getType() : existing.item().isSimilar(item));
            if (same) {
                say(player, "&cТакой товар уже есть в категории.");
                plugin.playSound(player, "error");
                return;
            }
        }
        SellerProduct product = new SellerProduct(category.freeProductId(item.getType().name()), item);
        product.setMatch(mode);
        product.setPrice(plugin.getConfig().getDouble("selling.default-price", 1.0));
        product.setCurrency(plugin.getConfig().getString("selling.default-currency", "vault"));
        category.add(product);
        if (save(player, category)) plugin.playSound(player, "sell");
        // Show the new product on the last page.
        holder.page = Integer.MAX_VALUE;
        renderProducts(holder, player);
    }

    private void productListClick(SellerHolder holder, Player player, SellerCategory category, SellerProduct product,
                                  ClickType type) {
        switch (type) {
            case LEFT -> {
                click(player);
                openProduct(player, category.id(), product.id());
            }
            case RIGHT -> {
                product.setEnabled(!product.enabled());
                if (save(player, category)) click(player);
                renderProducts(holder, player);
            }
            case SHIFT_LEFT, SHIFT_RIGHT -> {
                if (category.move(product.id(), type == ClickType.SHIFT_LEFT ? -1 : 1)) save(player, category);
                click(player);
                renderProducts(holder, player);
            }
            case DROP, CONTROL_DROP -> confirmProductDelete(player, category, product,
                    () -> openProducts(player, category.id(), holder.page));
            default -> {
            }
        }
    }

    private void confirmProductDelete(Player player, SellerCategory category, SellerProduct product, Runnable done) {
        confirm(player, "Удалить товар " + plugin.itemName(product.item()) + "?",
                List.of(" " + Icons.BAD + "Это действие нельзя отменить"),
                () -> {
                    category.remove(product.id());
                    if (save(player, category)) say(player, "&aТовар удалён.");
                    done.run();
                }, done);
    }

    // ---------------------------------------------------------------- one product

    public void openProduct(Player player, String categoryId, String productId) {
        SellerCategory category = plugin.getRegistry().category(categoryId);
        if (category == null || category.product(productId) == null) {
            openCategories(player, 0);
            return;
        }
        SellerHolder holder = open(player, 54, "&0Товар · " + productId, new SellerHolder(SellerHolder.Kind.EDITOR));
        holder.categoryId = categoryId;
        holder.productId = productId;
        renderProduct(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderProduct(SellerHolder holder, Player player) {
        SellerCategory category = plugin.getRegistry().category(holder.categoryId);
        SellerProduct product = category == null ? null : category.product(holder.productId);
        if (product == null) {
            openCategories(player, 0);
            return;
        }
        holder.clear();
        EconomyService.Currency currency = plugin.getEconomies().find(product.currency());

        List<String> head = new ArrayList<>();
        head.add("");
        head.addAll(Icons.row("ID", product.id()));
        head.addAll(Icons.row("Цена за 1 шт.", plugin.formatMoney(product.currency(), product.price())));
        head.add("");
        head.add(" " + Icons.DIM + "Кликните по предмету в своём инвентаре,");
        head.add(" " + Icons.DIM + "чтобы заменить образец");
        holder.set(4, Icons.withExtraLore(product.item(), Icons.colorize(head)));

        for (int i = 0; i < PRICE_STEPS.length; i++) {
            double step = PRICE_STEPS[i];
            holder.set(21 - i, stepButton(Material.RED_STAINED_GLASS_PANE, "-", step), (who, type) -> changePrice(holder, who, category, product, -delta(step, type)));
            holder.set(23 + i, stepButton(Material.LIME_STAINED_GLASS_PANE, "+", step), (who, type) -> changePrice(holder, who, category, product, delta(step, type)));
        }
        holder.set(22, Icons.head(SellerDesign.REWARD_COINS, Icons.ACCENT + "Цена", join(
                Icons.row("За 1 шт.", plugin.formatMoney(product.currency(), product.price())), "",
                Icons.click("ЛКМ", "Ввести точное число")).toArray(String[]::new)), (who, type) -> {
            click(who);
            plugin.getMenus().ask(who, "Введите цену за 1 шт. (число, например 2.5)", text -> {
                Double price = parsePrice(text);
                if (price == null) say(who, "&cЦена должна быть числом от 0 до 1 000 000 000.");
                else {
                    product.setPrice(price);
                    save(who, category);
                }
                openProduct(who, category.id(), product.id());
            }, () -> openProduct(who, category.id(), product.id()));
        });

        holder.set(29, Icons.head(SellerDesign.REWARD_POINTS, Icons.ACCENT + "Валюта", join(
                Icons.row("Сейчас", currency.id() + (currency.available() ? "" : " (недоступна)")), "",
                " " + Icons.DIM + "Vault — деньги, PlayerPoints — поинты", "",
                Icons.click("ЛКМ", "Сменить")).toArray(String[]::new)), (who, type) -> {
            List<EconomyService.Currency> all = plugin.getEconomies().currencies();
            int index = 0;
            for (int i = 0; i < all.size(); i++) if (all.get(i).id().equals(product.currency())) index = i;
            product.setCurrency(all.get((index + 1) % all.size()).id());
            if (save(who, category)) click(who);
            renderProduct(holder, who);
        });

        holder.set(31, Icons.head(SellerDesign.TOGGLE, Icons.ACCENT + "Сравнение предметов", join(
                Icons.row("Сейчас", product.match() == MatchMode.MATERIAL ? "по материалу" : "точное совпадение"), "",
                " " + Icons.DIM + "По материалу — любой предмет этого типа",
                " " + Icons.DIM + "Точное — имя, описание и чары совпадают", "",
                Icons.click("ЛКМ", "Переключить")).toArray(String[]::new)), (who, type) -> {
            product.setMatch(product.match().next());
            if (save(who, category)) click(who);
            renderProduct(holder, who);
        });

        holder.set(33, Icons.head(SellerDesign.NO_KEYS, Icons.ACCENT + "Лимит в день", join(
                Icons.row("Сейчас", product.hasDailyLimit() ? product.dailyLimit() + " шт." : "без лимита"), "",
                " " + Icons.DIM + "На каждого игрока, сбрасывается в полночь", "",
                Icons.click("ЛКМ", "Изменить"), Icons.click("ПКМ", "Убрать лимит")).toArray(String[]::new)), (who, type) -> {
            click(who);
            if (type == ClickType.RIGHT) {
                product.setDailyLimit(SellerProduct.NO_LIMIT);
                save(who, category);
                renderProduct(holder, who);
                return;
            }
            plugin.getMenus().ask(who, "Введите лимит предметов в день (0 — без лимита)", text -> {
                try {
                    product.setDailyLimit(Integer.parseInt(text.trim()));
                    save(who, category);
                } catch (NumberFormatException ignored) {
                    say(who, "&cЛимит должен быть целым числом.");
                }
                openProduct(who, category.id(), product.id());
            }, () -> openProduct(who, category.id(), product.id()));
        });

        holder.set(35, Icons.item(Material.BEACON, "&#F6E58DЛимит на весь сервер", join(
                Icons.row("Сейчас", product.serverLimit() > 0 ? product.serverLimit() + " шт. в день" : "без лимита"),
                "", " " + Icons.DIM + "Сколько штук в день могут сдать ВСЕ игроки", " " + Icons.DIM + "вместе. Потом - до полуночи нельзя", "",
                Icons.click("ЛКМ", "Ввести число"), Icons.click("ПКМ", "Убрать лимит"))), (who, type) -> {
            click(who);
            if (type == ClickType.RIGHT) {
                product.setServerLimit(0);
                save(who, category);
                renderProduct(holder, who);
                return;
            }
            plugin.getMenus().ask(who, "Введите лимит штук в день на весь сервер (0 - без лимита)", text -> {
                try {
                    product.setServerLimit(Integer.parseInt(text.trim()));
                    save(who, category);
                } catch (NumberFormatException ignored) {
                    say(who, "&cНужно целое число.");
                }
                openProduct(who, category.id(), product.id());
            }, () -> openProduct(who, category.id(), product.id()));
        });

        holder.set(38, Icons.head(SellerDesign.TOGGLE, Icons.ACCENT + "Статус", join(
                Icons.row("Товар", onOff(product.enabled())), "", Icons.click("ЛКМ", "Переключить")).toArray(String[]::new)), (who, type) -> {
            product.setEnabled(!product.enabled());
            if (save(who, category)) click(who);
            renderProduct(holder, who);
        });

        List<String> commands = new ArrayList<>();
        commands.add("");
        if (product.commands().isEmpty()) commands.add(" " + Icons.DIM + "Команд нет");
        for (String command : product.commands()) commands.add(" " + Icons.DIM + "▸ " + Icons.VALUE + command);
        commands.add("");
        commands.add(" " + Icons.DIM + "Выполняются от консоли после продажи.");
        commands.add(" " + Icons.DIM + "{player} {amount} {total} {product}");
        commands.add("");
        commands.add(Icons.click("ЛКМ", "Добавить команду"));
        commands.add(Icons.click("ПКМ", "Убрать последнюю"));
        holder.set(40, Icons.head(SellerDesign.MENU, Icons.ACCENT + "Команды после продажи",
                commands.toArray(String[]::new)), (who, type) -> {
            click(who);
            if (type == ClickType.RIGHT) {
                List<String> next = new ArrayList<>(product.commands());
                if (!next.isEmpty()) next.remove(next.size() - 1);
                product.setCommands(next);
                save(who, category);
                renderProduct(holder, who);
            } else if (type == ClickType.LEFT) {
                plugin.getMenus().ask(who, "Введите команду без / (например: give {player} diamond 1)", text -> {
                    List<String> next = new ArrayList<>(product.commands());
                    next.add(text.startsWith("/") ? text.substring(1) : text);
                    product.setCommands(next);
                    save(who, category);
                    openProduct(who, category.id(), product.id());
                }, () -> openProduct(who, category.id(), product.id()));
            }
        });

        holder.set(42, Icons.item(Material.TNT, Icons.BAD + "Удалить товар", "", Icons.click("ЛКМ", "Удалить")), (who, type) ->
                confirmProductDelete(who, category, product, () -> openProducts(who, category.id(), 0)));

        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            product.setItem(item);
            if (save(who, category)) plugin.playSound(who, "sell");
            renderProduct(holder, who);
        });
        holder.set(SLOT_BACK, back("К списку товаров"), (who, type) -> {
            click(who);
            openProducts(who, category.id(), 0);
        });
        holder.fillEmpty(Icons.filler(Material.BLACK_STAINED_GLASS_PANE), 0, 53);
    }

    private ItemStack stepButton(Material material, String sign, double step) {
        return Icons.item(material, Icons.ACCENT + sign + number(step), "",
                Icons.click("ЛКМ", sign + number(step)),
                Icons.click("ПКМ", sign + number(step / 10.0)));
    }

    /** Left click moves the price by {@code step}, right click by a tenth of it. */
    private static double delta(double step, ClickType type) {
        return type == ClickType.RIGHT || type == ClickType.SHIFT_RIGHT ? step / 10.0 : step;
    }

    private void changePrice(SellerHolder holder, Player player, SellerCategory category, SellerProduct product,
                             double change) {
        double next = Math.round(Math.max(0.0, product.price() + change) * 100.0) / 100.0;
        product.setPrice(next);
        if (save(player, category)) click(player);
        renderProduct(holder, player);
    }

    // ---------------------------------------------------------------- confirmation

    private void confirm(Player player, String question, List<String> details, Runnable yes, Runnable no) {
        SellerHolder holder = open(player, 27, "&0Подтверждение", new SellerHolder(SellerHolder.Kind.EDITOR));
        holder.set(13, Icons.item(Material.PAPER, Icons.WARN + question, details));
        holder.set(11, Icons.item(Material.LIME_CONCRETE, "&aПодтвердить", "", Icons.click("ЛКМ", "Да")), (who, type) -> yes.run());
        holder.set(15, Icons.item(Material.RED_CONCRETE, "&cОтмена", "", Icons.click("ЛКМ", "Нет")), (who, type) -> no.run());
        holder.fillEmpty(Icons.filler(Material.BLACK_STAINED_GLASS_PANE), 0, 26);
        plugin.openGui(player, holder.getInventory());
    }
}
