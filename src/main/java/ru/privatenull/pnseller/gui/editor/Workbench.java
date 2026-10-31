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
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.seller.SellerBook;
import ru.privatenull.pnseller.seller.SellerType;
import ru.privatenull.pnseller.support.item.ItemFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * One seller's workbench, laid out like the Machine screen of pnCases: big sections in the first row, quick settings
 * with their current value below, undo, check and delete along the bottom.
 */
final class Workbench {

    private static final int PAGE_SIZE = 45;

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;

    Workbench(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
    }

    private SellerBook book() {
        return plugin.getSellers();
    }

    private boolean edit(Player player, String id, Consumer<YamlConfiguration> change) {
        boolean saved = book().edit(id, change);
        if (saved) kit.click(player);
        else kit.fail(player, "&cНе удалось сохранить скупщика &f" + id + "&c, подробности в консоли.");
        return saved;
    }

    // ------------------------------------------------------------------ screen

    void open(Player player, String id) {
        if (book().get(id) == null) {
            studio.home().open(player, 0);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Скупщик · С чего начать");
        holder.sellerId = id;
        render(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void render(SellerHolder holder, Player player) {
        Seller seller = book().get(holder.sellerId);
        if (seller == null) {
            studio.home().open(player, 0);
            return;
        }
        String id = seller.id();
        holder.clear();

        holder.set(4, kit.tile(SellerDesign.GUIDE, "Скупщик",
                EditorKit.text("Идите по шагам 1 → 4 слева направо.", "Всё сохраняется само, можно возвращаться.", "Под шагами видно, что уже готово"),
                EditorKit.params("Схема сейчас", Studio.schemeName(seller))));

        // The four steps, numbered so nobody has to guess where to click.
        List<String> schemeLore = new ArrayList<>();
        schemeLore.add("");
        schemeLore.add(" " + Icons.DIM + "Схема решает, как игрок продаёт:");
        schemeLore.add(" " + Icons.DIM + "кликом по товару или кладёт предметы сам");
        schemeLore.add("");
        schemeLore.add(" " + Icons.TEXT + "Сейчас: " + Icons.VALUE + Studio.schemeName(seller));
        for (String row : seller.layout().toRows()) schemeLore.add(" " + TemplateGallery.preview(row));
        schemeLore.add("");
        schemeLore.add(Icons.click("ЛКМ", "Выбрать другую схему"));
        holder.set(10, Icons.head(SellerDesign.BRUSH, Icons.ACCENT + "Шаг 1. Вид окна", schemeLore.toArray(String[]::new)), (who, click) -> {
            kit.click(who);
            studio.gallery().open(who, id);
        });
        holder.set(12, kit.tile(SellerDesign.FRAME, "Шаг 2. Расположить кнопки",
                EditorKit.text("Окно как его увидит игрок. Кликните по слоту:", "выберите кнопку из списка. Свой холст и", "сохранение схем тоже тут"),
                EditorKit.params("Рядов", String.valueOf(seller.layout().rows())),
                Icons.click("ЛКМ", "Открыть окно для правки")), (who, click) -> {
            kit.click(who);
            studio.canvas().open(who, id);
        });
        holder.set(14, kit.tile(SellerDesign.SHOP, "Шаг 3. Что скупаем и за сколько",
                EditorKit.text("Категории и товары: какие предметы", "покупаем, за сколько, лимиты"),
                EditorKit.params("Категорий", String.valueOf(plugin.getRegistry().all().size()),
                        "Товаров", String.valueOf(plugin.getRegistry().productCount())),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            studio.catalog().openCategories(who, 0);
        });
        holder.set(16, kit.tile(SellerDesign.MONEY_BAG, "Шаг 4. Деньги и бонусы",
                EditorKit.text("Знак валюты ($), звуки, спрос,", "уровни игроков, множители, бустеры"),
                new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            studio.settings().open(who);
        });

        // Checklist under the steps: green when done, red when the buyer cannot work yet.
        int products = plugin.getRegistry().productCount();
        boolean money = plugin.getEconomies().find("vault").available() || plugin.getEconomies().find("playerpoints").available();
        holder.set(19, status(true, "Вид окна выбран", "Игроки увидят окно «" + Studio.schemeName(seller) + "»", ""));
        holder.set(21, status(true, "Кнопки расставлены", "Этот шаг необязателен", "Расставлять можно в любой момент"));
        holder.set(23, status(products > 0, products > 0 ? "Товары есть" : "Нет товаров",
                products > 0 ? "Товаров в продаже: " + products : "Игроку нечего продавать", "Добавьте товары на шаге 3"));
        holder.set(25, status(money, money ? "Деньги подключены" : "Нет плагина денег",
                money ? "Выплаты работают" : "Нужен Vault или PlayerPoints", "Без него выплаты не пройдут"));

        // Small settings with their current value.
        holder.set(28, kit.tile(SellerDesign.NAME_TAG, "Заголовок окна",
                EditorKit.text("Надпись над окном; цвета & и &#RRGGBB"), EditorKit.params("Сейчас", seller.title()),
                Icons.click("ЛКМ", "Изменить")), (who, click) -> {
            kit.click(who);
            kit.ask(who, "Введите заголовок окна (поддерживаются & и &#RRGGBB)", text -> {
                edit(who, id, yaml -> yaml.set("title", text));
                open(who, id);
            }, () -> open(who, id));
        });
        holder.set(30, kit.tile(SellerDesign.LOCK, "Кто может открыть",
                EditorKit.text("Право доступа; пусто - всем игрокам"),
                EditorKit.params("Сейчас", seller.permission().isEmpty() ? "всем" : seller.permission()),
                Icons.click("ЛКМ", "Изменить"), Icons.click("ПКМ", "Открыть всем")), (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                edit(who, id, yaml -> yaml.set("permission", ""));
                render(holder, who);
                return;
            }
            kit.ask(who, "Введите право, например pnseller.vip (пусто = всем)", text -> {
                edit(who, id, yaml -> yaml.set("permission", text));
                open(who, id);
            }, () -> open(who, id));
        });
        ItemStack status = kit.tile(seller.enabled() ? SellerDesign.PLUS : SellerDesign.CROSS, "Скупщик включён",
                EditorKit.text("Выключенного игроки не откроют"), EditorKit.params("Сейчас", EditorKit.onOff(seller.enabled())),
                Icons.click("ЛКМ", "Переключить"));
        holder.set(32, seller.enabled() ? Icons.glow(status) : status, (who, click) -> {
            edit(who, id, yaml -> yaml.set("enabled", !seller.enabled()));
            render(holder, who);
        });
        holder.set(34, kit.tile(SellerDesign.REWARD_COMMAND, "Своя команда",
                EditorKit.text("Ещё одна команда, открывающая скупщика", "для игроков (без /). /seller для них тоже работает"),
                EditorKit.params("Сейчас", seller.commands().isEmpty() ? "нет" : "/" + String.join(", /", seller.commands())),
                Icons.click("ЛКМ", "Добавить"), Icons.click("ПКМ", "Убрать последнюю")), (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                List<String> next = new ArrayList<>(seller.commands());
                if (!next.isEmpty()) next.remove(next.size() - 1);
                edit(who, id, yaml -> yaml.set("commands", next));
                render(holder, who);
            } else if (click == ClickType.LEFT) {
                kit.ask(who, "Введите команду без / (например: buyer)", text -> {
                    String command = text.toLowerCase(Locale.ROOT).replace("/", "").trim();
                    if (command.isEmpty() || command.contains(" ")) {
                        kit.fail(who, "&cКоманда должна быть одним словом.");
                    } else if (plugin.getServer().getCommandMap().getCommand(command) != null
                            || (plugin.getSellers().byCommand(command) != null && !id.equals(plugin.getSellers().byCommand(command).id()))) {
                        kit.fail(who, "&cКоманда /" + command + " уже занята. Придумайте другую.");
                    } else {
                        List<String> next = new ArrayList<>(seller.commands());
                        next.add(command);
                        edit(who, id, yaml -> yaml.set("commands", next));
                    }
                    open(who, id);
                }, () -> open(who, id));
            }
        });
        if (seller.manual()) {
            holder.set(22, kit.tile(Material.ITEM_FRAME, "Расставить товары на витрине",
                    EditorKit.text("Выберите слот и кликните предметом", "из своего инвентаря - товар встанет туда"),
                    EditorKit.params("Закреплено", String.valueOf(seller.pins().size())),
                    Icons.click("ЛКМ", "Открыть витрину")), (who, click) -> {
                kit.click(who);
                studio.showcase().open(who, id);
            });
        }

        holder.set(40, kit.tile(SellerDesign.TROPHY, "Задания",
                EditorKit.text("Линии заданий для игроков: открываются", "по очереди или сразу, с наградами и финалом"),
                EditorKit.params("Линий", String.valueOf(plugin.getQuests().lines().size()),
                        "Заданий", String.valueOf(plugin.getQuests().questCount())),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            studio.quests().lines(who);
        });

        // Bottom row: tools.
        holder.set(46, kit.tile(SellerDesign.EYE, "Посмотреть как игрок",
                EditorKit.text("Откроет окно так, как его видят игроки"), new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            plugin.getMenus().openSeller(who, id, null);
        });
        holder.set(52, kit.tile(SellerDesign.VAULT, "Лимиты на весь сервер",
                EditorKit.text("Бюджет скупщика на день и сколько", "штук товара можно сдать за день"),
                EditorKit.params("Бюджет", seller.budget() > 0.0 ? plugin.formatMoney(seller.budgetCurrency(), seller.budget()) : "не задан"),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            openLimits(who, id);
        });
        kit.navigation(holder, null, null, "Скупщик", "Это главная страница настройки");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    private ItemStack status(boolean done, String title, String line, String hint) {
        List<String> lore = new ArrayList<>();
        lore.add("");
        lore.add(" " + Icons.TEXT + line);
        if (!hint.isEmpty()) lore.add(" " + Icons.DIM + hint);
        return Icons.item(done ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                (done ? "&#7DDC8F✔ " : "&#FF8A8A✘ ") + title, lore);
    }

    // ------------------------------------------------------------------ limits for the whole server

    void openLimits(Player player, String id) {
        if (book().get(id) == null) {
            studio.home().open(player, 0);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Лимиты на весь сервер");
        holder.sellerId = id;
        renderLimits(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderLimits(SellerHolder holder, Player player) {
        Seller seller = book().get(holder.sellerId);
        if (seller == null) {
            studio.home().open(player, 0);
            return;
        }
        String id = seller.id();
        holder.clear();
        holder.set(4, kit.tile(SellerDesign.VAULT, "Лимиты на весь сервер",
                EditorKit.text("Лимиты общие для всех игроков вместе", "и сбрасываются в полночь по времени сервера"), new String[0][]));
        boolean budgeted = seller.budget() > 0.0;
        String limitCurrency = seller.budgetCurrency();
        ItemStack budget = kit.tile(SellerDesign.GOLD_INGOTS, "Бюджет скупщика на день",
                EditorKit.text("Сколько денег скупщик выплатит за день", "ВСЕМУ серверу вместе. Закончился - ждём полночь"),
                budgeted
                        ? EditorKit.params("Лимит", plugin.formatMoney(limitCurrency, seller.budget()),
                        "Потрачено сегодня", plugin.formatMoney(limitCurrency, plugin.getLimits().budgetSpent(id)),
                        "Валюта", limitCurrency.equalsIgnoreCase("vault") ? "деньги" : "поинты")
                        : EditorKit.params("Сейчас", "без бюджета"),
                Icons.click("ЛКМ", "Ввести сумму"), Icons.click("ПКМ", "Выключить"), Icons.click("Shift + ЛКМ", "Деньги / поинты"));
        holder.set(20, budgeted ? Icons.glow(budget) : budget, (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                edit(who, id, yaml -> yaml.set("budget", null));
                renderLimits(holder, who);
                return;
            }
            if (click == ClickType.SHIFT_LEFT) {
                String next = limitCurrency.equalsIgnoreCase("vault") ? "playerpoints" : "vault";
                edit(who, id, yaml -> yaml.set("budget.currency", next));
                renderLimits(holder, who);
                return;
            }
            kit.ask(who, "Введите бюджет на день для всего сервера, например 300000 (0 - выключить)", text -> {
                try {
                    double value = Double.parseDouble(text.replace(',', '.').replace(" ", ""));
                    if (!Double.isFinite(value) || value < 0.0) throw new NumberFormatException();
                    edit(who, id, yaml -> {
                        if (value <= 0.0) yaml.set("budget", null);
                        else {
                            yaml.set("budget.daily", value);
                            if (!yaml.contains("budget.currency")) yaml.set("budget.currency", "vault");
                        }
                    });
                } catch (NumberFormatException failure) {
                    kit.fail(who, "&cНужно положительное число.");
                }
                openLimits(who, id);
            }, () -> openLimits(who, id));
        });
        holder.set(24, kit.tile(SellerDesign.HOURGLASS, "Начать день заново",
                EditorKit.text("Обнулить счётчики на сегодня:", "бюджет скупщика и лимиты товаров на весь сервер"),
                new String[0][], Icons.click("ЛКМ", "Сбросить")), (who, click) -> {
            plugin.getLimits().reset();
            kit.ok(who);
            kit.say(who, "&aСчётчики на сегодня сброшены.");
            renderLimits(holder, who);
        });

        holder.set(22, kit.tile(SellerDesign.CHEST, "Лимит на отдельный товар",
                EditorKit.text("Например: не больше 100 яблок в день", "на весь сервер. Задаётся у самого товара:", "Шаг 3 → категория → товар → «Лимит на весь сервер»"),
                new String[0][]));
        kit.navigation(holder, "Назад", who -> open(who, id), "Лимиты", "Бюджет и лимиты товаров");
        holder.fillEmpty(kit.filler(), 0, 53);
    }
}
