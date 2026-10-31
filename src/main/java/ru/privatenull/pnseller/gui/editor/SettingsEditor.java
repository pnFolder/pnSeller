package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.support.config.AtomicYamlStore;
import ru.privatenull.pnseller.support.text.TimeText;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Editor screens for config.yml: global settings, buyer levels, permission multipliers and boosters. */
final class SettingsEditor {

    private static final List<String> CLICK_AMOUNTS = List.of("1", "8", "16", "32", "64", "all");
    private static final List<String> SEPARATORS = List.of(",", " ", "");
    private static final int PAGE_SIZE = 36;

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Consumer<Player> backToHub;

    SettingsEditor(PnSellerPlugin plugin, EditorKit kit, Consumer<Player> backToHub) {
        this.plugin = plugin;
        this.kit = kit;
        this.backToHub = backToHub;
    }

    // ------------------------------------------------------------------ config access

    private boolean save(Player player) {
        File file = new File(plugin.getDataFolder(), "config.yml");
        boolean saved = AtomicYamlStore.save(plugin.getConfig(), file, plugin.getLogger());
        if (!saved) kit.fail(player, "&cНе удалось сохранить config.yml, подробности в консоли.");
        else kit.click(player);
        return saved;
    }

    private void set(Player player, String path, Object value) {
        Object previous = plugin.getConfig().get(path);
        plugin.getConfig().set(path, value);
        if (!save(player)) plugin.getConfig().set(path, previous);
    }

    private boolean flag(String path, boolean fallback) {
        return plugin.getConfig().getBoolean(path, fallback);
    }

    // ------------------------------------------------------------------ main settings

    private static final int MONEY = 0;
    private static final int SELLING = 1;
    private static final int DEMAND = 2;
    private static final int LOOK = 3;
    private static final String[] AMOUNT_FORMATS = {"{amount}{symbol}", "{symbol}{amount}", "{amount} {symbol}"};

    /** The front page: a few big sections, each opens its own screen with only a handful of buttons. */
    void open(Player player) {
        SellerHolder holder = kit.create(54, "&0Деньги и бонусы");
        holder.clear();
        holder.set(4, kit.tile(SellerDesign.MONEY_BAG, "Деньги и бонусы",
                EditorKit.text("Здесь настраивается всё про деньги:", "как показывается сумма, как продают игроки,", "акции, уровни и бонусы"),
                EditorKit.params("Пример суммы", plugin.formatMoney("vault", 1234.5))));
        holder.set(10, kit.tile(SellerDesign.GOLD_INGOTS, "Деньги",
                EditorKit.text("Знак валюты ($), как писать сумму,", "цена и валюта нового товара"),
                EditorKit.params("Знак", plugin.getConfig().getString("currency.vault.symbol", "$")),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> openSub(who, MONEY));
        holder.set(12, kit.tile(SellerDesign.SHOP, "Продажа",
                EditorKit.text("Сколько штук продаёт один клик,", "пауза между кликами, сообщения"),
                EditorKit.params("Клик ЛКМ продаёт", amountText("left")),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> openSub(who, SELLING));
        holder.set(14, kit.tile(SellerDesign.CLOCK, "Спрос и автопродажа",
                EditorKit.text("Акции: часть товаров покупаем дороже.", "Авто-скупщик продаёт сам"),
                EditorKit.params("Повышенный спрос", EditorKit.onOff(flag("demand.enabled", true))),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> openSub(who, DEMAND));
        holder.set(16, kit.tile(SellerDesign.SPEAKER, "Звук и вид",
                EditorKit.text("Звуки, громкость, плавное открытие окна"),
                EditorKit.params("Звуки", EditorKit.onOff(flag("sounds.enabled", true))),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> openSub(who, LOOK));

        holder.set(29, kit.tile(SellerDesign.TROPHY, "Уровни игроков",
                EditorKit.text("Чем больше продал игрок, тем выше уровень", "и тем больше он получает за продажу"),
                EditorKit.params("Уровней", String.valueOf(plugin.getProgression().levels().size())),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            openLevels(who);
        });
        holder.set(31, kit.tile(SellerDesign.DIAMOND, "Бонусы по группам",
                EditorKit.text("VIP и другие группы получают больше", "денег: выдаётся по праву игрока"),
                new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            openMultipliers(who, 0);
        });
        holder.set(33, kit.tile(SellerDesign.PERCENT, "Бустеры",
                EditorKit.text("Временная акция: выплаты x2 на час", "для всех или для одного игрока"),
                new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            openBoosters(who, 0);
        });
        kit.navigation(holder, "Назад", backToHub, "Деньги и бонусы", "Выберите раздел");
        holder.fillEmpty(kit.filler(), 0, 53);
        plugin.openGui(player, holder.getInventory());
    }

    private void openSub(Player player, int section) {
        kit.click(player);
        SellerHolder holder = kit.create(54, "&0" + switch (section) {
            case MONEY -> "Деньги · знак и вид суммы";
            case SELLING -> "Продажа · клики";
            case DEMAND -> "Спрос и автопродажа";
            default -> "Звук и вид";
        });
        holder.page = section;
        renderSub(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderSub(SellerHolder holder, Player player) {
        holder.clear();
        var config = plugin.getConfig();
        int section = holder.page;
        switch (section) {
            case MONEY -> {
                holder.set(4, kit.tile(SellerDesign.MONEY_BAG, "Так увидят игроки",
                        EditorKit.text("Пример суммы с вашими настройками"),
                        EditorKit.params("Деньги", plugin.formatMoney("vault", 1234.5), "Поинты", plugin.formatMoney("playerpoints", 1234.5))));
                text(holder, 10, Material.GOLD_NUGGET, "Знак денег", "currency.vault.symbol", "$", "Что писать после суммы: $, монет, ₽");
                holder.set(12, button(Material.PAPER, "Как писать сумму", List.of("Где стоит знак: 100$ или $100 или 100 $"),
                        plugin.formatMoney("vault", 100), "ЛКМ", "Следующий вариант"), (who, click) -> {
                    String now = config.getString("currency.vault.format", "{amount}{symbol}");
                    int index = Math.max(0, List.of(AMOUNT_FORMATS).indexOf(now));
                    set(who, "currency.vault.format", AMOUNT_FORMATS[(index + 1) % AMOUNT_FORMATS.length]);
                    renderSub(holder, who);
                });
                text(holder, 14, Material.PRISMARINE_CRYSTALS, "Знак поинтов", "currency.playerpoints.symbol", "поинтов", "Что писать после суммы в поинтах");
                holder.set(16, button(Material.HOPPER, "Разделитель тысяч", List.of("Как разделять разряды: 1,234 или 1 234 или 1234"),
                        separatorExample(), "ЛКМ", "Следующий вариант"), (who, click) -> {
                    int index = Math.max(0, SEPARATORS.indexOf(config.getString("currency.thousands-separator", ",")));
                    set(who, "currency.thousands-separator", SEPARATORS.get((index + 1) % SEPARATORS.size()));
                    renderSub(holder, who);
                });
                holder.set(28, toggle(Material.ENDER_CHEST, "Формат денег от плагина экономики", "currency.use-economy-format", false),
                        (who, click) -> flip(holder, who, "currency.use-economy-format", false));
                holder.set(30, button(Material.NAME_TAG, "Цена нового товара", List.of("Ставится, когда вы добавляете товар"),
                        EditorKit.number(config.getDouble("selling.default-price", 1.0)), "ЛКМ", "Ввести число"), (who, click) -> {
                    kit.click(who);
                    kit.ask(who, "Введите цену нового товара (число)", text -> {
                        try {
                            set(who, "selling.default-price", Math.max(0.0, Double.parseDouble(text.replace(',', '.'))));
                        } catch (NumberFormatException failure) {
                            kit.fail(who, "&cНужно число.");
                        }
                        openSub(who, MONEY);
                    }, () -> openSub(who, MONEY));
                });
                boolean vault = config.getString("selling.default-currency", "vault").equals("vault");
                holder.set(32, button(Material.SUNFLOWER, "Чем платим за новый товар", List.of("Деньги (Vault) или поинты (PlayerPoints)"),
                        vault ? "деньги" : "поинты", "ЛКМ", "Сменить"), (who, click) -> {
                    set(who, "selling.default-currency", vault ? "playerpoints" : "vault");
                    renderSub(holder, who);
                });
            }
            case SELLING -> {
                holder.set(4, kit.tile(SellerDesign.SHOP, "Сколько штук продаёт клик",
                        EditorKit.text("Игрок кликает по товару в окне.", "Здесь задано, сколько штук уйдёт за один клик"), new String[0][]));
                String[] keys = {"left", "right", "shift-left", "shift-right"};
                String[] names = {"Клик ЛКМ", "Клик ПКМ", "Shift + ЛКМ", "Shift + ПКМ"};
                int[] slots = {10, 12, 14, 16};
                for (int i = 0; i < keys.length; i++) {
                    String path = "selling.click-amounts." + keys[i];
                    holder.set(slots[i], button(Material.EMERALD, names[i] + " по товару", List.of("Сколько штук продаётся за клик"),
                            config.getString(path, "1").equals("all") ? "всё что есть" : config.getString(path, "1") + " шт.",
                            "ЛКМ", "Сменить: 1 → 8 → 16 → 32 → 64 → всё"), (who, click) -> {
                        int index = Math.max(0, CLICK_AMOUNTS.indexOf(config.getString(path, "1")));
                        set(who, path, CLICK_AMOUNTS.get((index + 1) % CLICK_AMOUNTS.size()));
                        renderSub(holder, who);
                    });
                }
                holder.set(28, stepper(Material.REPEATER, "Пауза между продажами, мс",
                        String.valueOf(config.getInt("selling.click-cooldown-ms", 150)), "+50"), (who, click) -> {
                    int next = config.getInt("selling.click-cooldown-ms", 150) + (click == ClickType.RIGHT ? -50 : 50);
                    set(who, "selling.click-cooldown-ms", Math.max(0, Math.min(5000, next)));
                    renderSub(holder, who);
                });
                holder.set(30, toggle(Material.WRITABLE_BOOK, "Список проданных в чате", "messages.sold-details", true),
                        (who, click) -> flip(holder, who, "messages.sold-details", true));
                holder.set(32, toggle(Material.SPYGLASS, "Сумма над панелью быстрого доступа", "messages.sold-actionbar", true),
                        (who, click) -> flip(holder, who, "messages.sold-actionbar", true));
            }
            case DEMAND -> {
                holder.set(4, kit.tile(SellerDesign.CLOCK, "Как работает спрос",
                        EditorKit.text("Каждые N минут выбирается несколько товаров,", "и их покупают дороже. Игрокам это видно в окне"),
                        EditorKit.params("Сейчас в спросе", String.valueOf(plugin.getProgression().demandKeys().size()) + " товар.")));
                holder.set(10, toggle(Material.CLOCK, "Повышенный спрос", "demand.enabled", true), (who, click) -> flip(holder, who, "demand.enabled", true));
                holder.set(12, stepper(Material.CHEST, "Товаров в спросе", String.valueOf(config.getInt("demand.count", 3)), "+1"), (who, click) -> {
                    set(who, "demand.count", Math.max(0, Math.min(20, config.getInt("demand.count", 3) + (click == ClickType.RIGHT ? -1 : 1))));
                    plugin.getProgression().rotateDemand();
                    renderSub(holder, who);
                });
                holder.set(14, stepper(Material.GOLD_INGOT, "Множитель спроса", "x" + EditorKit.number(config.getDouble("demand.multiplier", 1.5)), "+0.1"), (who, click) -> {
                    double next = Math.round((config.getDouble("demand.multiplier", 1.5) + (click == ClickType.RIGHT ? -0.1 : 0.1)) * 10.0) / 10.0;
                    set(who, "demand.multiplier", Math.max(1.0, Math.min(10.0, next)));
                    renderSub(holder, who);
                });
                holder.set(16, stepper(Material.COMPARATOR, "Смена спроса, мин", String.valueOf(config.getInt("demand.rotate-minutes", 60)), "+10"), (who, click) -> {
                    int next = config.getInt("demand.rotate-minutes", 60) + (click == ClickType.RIGHT ? -10 : 10);
                    set(who, "demand.rotate-minutes", Math.max(1, Math.min(1440, next)));
                    renderSub(holder, who);
                });
                holder.set(28, button(Material.DROPPER, "Сменить спрос сейчас", List.of("Выбрать новые товары наугад"),
                        plugin.getProgression().demandKeys().size() + " в спросе", "ЛКМ", "Обновить"), (who, click) -> {
                    plugin.getProgression().rotateDemand();
                    kit.ok(who);
                    renderSub(holder, who);
                });
                holder.set(32, toggle(Material.COMPASS, "Биржа цен", "market.enabled", false), (who, click) -> flip(holder, who, "market.enabled", false));
                holder.set(34, stepper(Material.ANVIL, "Чувствительность биржи", String.valueOf(config.getInt("market.sensitivity", 2048)), "+256"), (who, click) -> {
                    int next = config.getInt("market.sensitivity", 2048) + (click == ClickType.RIGHT ? -256 : 256);
                    set(who, "market.sensitivity", Math.max(64, Math.min(1_000_000, next)));
                    renderSub(holder, who);
                });
                holder.set(30, stepper(Material.HOPPER, "Авто-скупщик, секунд", String.valueOf(config.getInt("auto-sell.interval-seconds", 10)), "+5"), (who, click) -> {
                    int next = config.getInt("auto-sell.interval-seconds", 10) + (click == ClickType.RIGHT ? -5 : 5);
                    set(who, "auto-sell.interval-seconds", Math.max(1, Math.min(600, next)));
                    renderSub(holder, who);
                });
            }
            default -> {
                holder.set(4, kit.tile(SellerDesign.SPEAKER, "Звук и вид",
                        EditorKit.text("Как окно звучит и появляется"), new String[0][]));
                holder.set(10, toggle(Material.NOTE_BLOCK, "Звуки", "sounds.enabled", true), (who, click) -> flip(holder, who, "sounds.enabled", true));
                holder.set(12, stepper(Material.JUKEBOX, "Громкость звуков", EditorKit.number(config.getDouble("sounds.volume", 0.6)), "+0.1"), (who, click) -> {
                    double next = Math.round((config.getDouble("sounds.volume", 0.6) + (click == ClickType.RIGHT ? -0.1 : 0.1)) * 10.0) / 10.0;
                    set(who, "sounds.volume", Math.max(0.0, Math.min(1.0, next)));
                    renderSub(holder, who);
                });
                holder.set(14, toggle(Material.ENDER_EYE, "Плавное открытие меню", "gui.open-animation", true),
                        (who, click) -> flip(holder, who, "gui.open-animation", true));
                holder.set(16, button(Material.REDSTONE_LAMP, "Обновление открытого окна", List.of("Как часто окно обновляется само, в тиках", "(20 тиков = 1 секунда; после перезапуска)"),
                        String.valueOf(config.getInt("gui.refresh-ticks", 10)), "ЛКМ", "Сменить: 5 → 10 → 20 → 40"), (who, click) -> {
                    int[] options = {5, 10, 20, 40};
                    int current = config.getInt("gui.refresh-ticks", 10);
                    int next = options[0];
                    for (int i = 0; i < options.length; i++) if (options[i] == current) next = options[(i + 1) % options.length];
                    set(who, "gui.refresh-ticks", next);
                    renderSub(holder, who);
                });
            }
        }
        kit.navigation(holder, "Назад", this::open, "Деньги и бонусы", "Каждая кнопка показывает, что стоит сейчас");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    private String separatorExample() {
        String separator = plugin.getConfig().getString("currency.thousands-separator", ",");
        return separator.isEmpty() ? "1234567 (без разделителя)" : "1" + separator + "234" + separator + "567";
    }

    private String amountText(String key) {
        String value = plugin.getConfig().getString("selling.click-amounts." + key, "1");
        return "all".equals(value) ? "всё что есть" : value + " шт.";
    }

    private void flip(SellerHolder holder, Player player, String path, boolean fallback) {
        set(player, path, !flag(path, fallback));
        renderSub(holder, player);
    }

    private static final Map<String, String> ABOUT = Map.ofEntries(
            Map.entry("Звуки", "Щелчки, звук продажи и ошибки"),
            Map.entry("Громкость звуков", "От 0 (тихо) до 1 (громко)"),
            Map.entry("Плавное открытие меню", "Предметы появляются по одному, а не разом"),
            Map.entry("Пауза между продажами, мс", "Защита от случайных двойных кликов"),
            Map.entry("Список проданных в чате", "После продажи писать в чат, что именно продано"),
            Map.entry("Сумма над панелью быстрого доступа", "Показывать +сумму над строкой с предметами"),
            Map.entry("Биржа цен", "Чем больше продают товар, тем он дешевле; цена со временем восстанавливается"),
            Map.entry("Чувствительность биржи", "Сколько проданных штук роняют цену вдвое (больше = цена падает медленнее)"),
            Map.entry("Повышенный спрос", "Несколько товаров по таймеру покупаются дороже"),
            Map.entry("Товаров в спросе", "Сколько товаров одновременно в повышенном спросе"),
            Map.entry("Множитель спроса", "Во сколько раз дороже покупаем товар в спросе"),
            Map.entry("Смена спроса, мин", "Как часто выбираются новые товары (после перезапуска)"),
            Map.entry("Авто-скупщик, секунд", "Как часто авто-скупщик продаёт предметы игрока (после перезапуска)"),
            Map.entry("Формат денег от плагина экономики", "Брать оформление суммы из Vault, а не из этих настроек"));

    private static List<String> aboutLines(String name) {
        String text = ABOUT.get(name);
        return text == null ? List.of() : List.of("", " " + Icons.DIM + text);
    }

    /** On/off switch: green and glowing when on, red when off. */
    private ItemStack toggle(Material icon, String name, String path, boolean fallback) {
        boolean on = flag(path, fallback);
        List<String> lore = new ArrayList<>(aboutLines(name));
        lore.add("");
        lore.add(" " + Icons.TEXT + "Сейчас: " + (on ? "&aвключено" : "&cвыключено"));
        lore.add("");
        lore.add(Icons.click("ЛКМ", on ? "Выключить" : "Включить"));
        ItemStack item = Icons.head(on ? SellerDesign.PLUS : SellerDesign.CROSS, (on ? "&#7DDC8F" : Icons.BAD) + name, lore.toArray(String[]::new));
        return on ? Icons.glow(item) : item;
    }

    /** A number changed with left click (more) and right click (less). */
    private ItemStack stepper(Material icon, String name, String value, String step) {
        List<String> lore = new ArrayList<>(aboutLines(name));
        lore.add("");
        lore.add(" " + Icons.TEXT + "Сейчас: " + Icons.VALUE + value);
        lore.add("");
        lore.add(Icons.click("ЛКМ", "Больше (" + step + ")"));
        lore.add(Icons.click("ПКМ", "Меньше"));
        return Icons.head(headFor(icon), "&#F6E58D" + name, lore.toArray(String[]::new));
    }

    private ItemStack button(Material icon, String name, List<String> about, String value, String key, String action) {
        List<String> lore = new ArrayList<>();
        lore.add("");
        for (String line : about) lore.add(" " + Icons.DIM + line);
        lore.add("");
        lore.add(" " + Icons.TEXT + "Сейчас: " + Icons.VALUE + value);
        lore.add("");
        lore.add(Icons.click(key, action));
        return Icons.head(headFor(icon), "&#F6E58D" + name, lore.toArray(String[]::new));
    }

    /** The head that stands for a setting; its old item icon only picks which one. */
    private static String headFor(Material icon) {
        return switch (icon) {
            case GOLD_NUGGET, GOLD_INGOT -> SellerDesign.MONEY_BAG;
            case CLOCK, REPEATER, COMPARATOR -> SellerDesign.CLOCK;
            case JUKEBOX, NOTE_BLOCK -> SellerDesign.SPEAKER;
            case ENDER_CHEST, HOPPER -> SellerDesign.VAULT;
            case NAME_TAG, PAPER -> SellerDesign.NAME_TAG;
            case EMERALD, SUNFLOWER -> SellerDesign.SHOP;
            case CHEST, DROPPER -> SellerDesign.CHEST;
            case COMPASS -> SellerDesign.PERCENT;
            default -> SellerDesign.GEAR;
        };
    }

    /** A button that asks for a line of text and stores it at {@code path}. */
    private void text(SellerHolder holder, int slot, Material icon, String name, String path, String fallback, String hint) {
        holder.set(slot, button(icon, name, List.of(hint), plugin.getConfig().getString(path, fallback), "ЛКМ", "Изменить"), (who, click) -> {
            kit.click(who);
            kit.ask(who, "Введите значение: " + name.toLowerCase(java.util.Locale.ROOT), input -> {
                set(who, path, input);
                openSub(who, holder.page);
            }, () -> openSub(who, holder.page));
        });
    }

    // ------------------------------------------------------------------ levels

    void openLevels(Player player) {
        SellerHolder holder = kit.create(54, "&0Уровни скупщика");
        renderLevels(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private List<Map<String, Object>> levelMaps() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<?, ?> entry : plugin.getConfig().getMapList("levels")) {
            Map<String, Object> copy = new LinkedHashMap<>();
            copy.put("name", String.valueOf(entry.get("name")));
            copy.put("sold", entry.get("sold") instanceof Number n ? n.longValue() : 0L);
            copy.put("multiplier", entry.get("multiplier") instanceof Number n ? n.doubleValue() : 1.0);
            result.add(copy);
        }
        result.sort((a, b) -> Long.compare((Long) a.get("sold"), (Long) b.get("sold")));
        return result;
    }

    private void saveLevels(Player player, List<Map<String, Object>> levels) {
        set(player, "levels", levels);
        plugin.getProgression().reload();
    }

    private void renderLevels(SellerHolder holder, Player player) {
        holder.clear();
        List<Map<String, Object>> levels = levelMaps();
        for (int i = 0; i < Math.min(levels.size(), 45); i++) {
            int index = i;
            Map<String, Object> level = levels.get(i);
            holder.set(i, Icons.item(Material.EXPERIENCE_BOTTLE, Icons.ACCENT + level.get("name"), EditorKit.join(List.of(""),
                    " " + Icons.TEXT + "Нужно продать: " + Icons.VALUE + level.get("sold"),
                    " " + Icons.TEXT + "Множитель: " + Icons.VALUE + "x" + EditorKit.number((Double) level.get("multiplier")), "",
                    Icons.click("ЛКМ", "Название"), Icons.click("ПКМ", "Множитель"),
                    Icons.click("Shift + ЛКМ", "Сколько нужно продать"), Icons.click("Q", "Удалить"))), (who, click) -> {
                switch (click) {
                    case LEFT -> kit.ask(who, "Введите название уровня", text -> {
                        levels.get(index).put("name", text);
                        saveLevels(who, levels);
                        openLevels(who);
                    }, () -> openLevels(who));
                    case RIGHT -> kit.ask(who, "Введите множитель уровня (например 1.2)", text -> {
                        try {
                            levels.get(index).put("multiplier", Math.max(0.0, Double.parseDouble(text.replace(',', '.'))));
                            saveLevels(who, levels);
                        } catch (NumberFormatException failure) {
                            kit.fail(who, "&cНужно число.");
                        }
                        openLevels(who);
                    }, () -> openLevels(who));
                    case SHIFT_LEFT, SHIFT_RIGHT -> kit.ask(who, "Сколько предметов нужно продать для этого уровня (целое число)", text -> {
                        try {
                            levels.get(index).put("sold", Math.max(0L, Long.parseLong(text.trim())));
                            saveLevels(who, levels);
                        } catch (NumberFormatException failure) {
                            kit.fail(who, "&cНужно целое число.");
                        }
                        openLevels(who);
                    }, () -> openLevels(who));
                    case DROP, CONTROL_DROP -> {
                        if (levels.size() <= 1) {
                            kit.fail(who, "&cДолжен остаться хотя бы один уровень.");
                            return;
                        }
                        levels.remove(index);
                        saveLevels(who, levels);
                        renderLevels(holder, who);
                    }
                    default -> {
                    }
                }
            });
        }
        holder.set(46, kit.back("К настройкам"), (who, click) -> {
            kit.click(who);
            open(who);
        });
        holder.set(49, Icons.head(SellerDesign.PURCHASE, Icons.ACCENT + "Новый уровень", "",
                Icons.click("ЛКМ", "Добавить")), (who, click) -> kit.ask(who, "Введите название нового уровня", text -> {
            long last = levels.isEmpty() ? 0L : (Long) levels.get(levels.size() - 1).get("sold");
            double lastMultiplier = levels.isEmpty() ? 1.0 : (Double) levels.get(levels.size() - 1).get("multiplier");
            Map<String, Object> level = new LinkedHashMap<>();
            level.put("name", text);
            level.put("sold", last + 1000L);
            level.put("multiplier", Math.round((lastMultiplier + 0.1) * 100.0) / 100.0);
            levels.add(level);
            saveLevels(who, levels);
            openLevels(who);
        }, () -> openLevels(who)));
        holder.fillEmpty(kit.filler(), 45, 53);
    }

    // ------------------------------------------------------------------ permission multipliers

    void openMultipliers(Player player, int page) {
        SellerHolder holder = kit.create(54, "&0Множители по праву");
        holder.page = page;
        renderMultipliers(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderMultipliers(SellerHolder holder, Player player) {
        holder.clear();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("multipliers");
        List<String> ids = section == null ? List.of() : new ArrayList<>(section.getKeys(false));
        for (int i = 0; i < Math.min(ids.size(), 45); i++) {
            String id = ids.get(i);
            String base = "multipliers." + id;
            holder.set(i, Icons.item(Material.GOLD_NUGGET, Icons.ACCENT + id, EditorKit.join(List.of(""),
                    " " + Icons.TEXT + "Право: " + Icons.VALUE + plugin.getConfig().getString(base + ".permission", "-"),
                    " " + Icons.TEXT + "Множитель: " + Icons.VALUE + "x" + EditorKit.number(plugin.getConfig().getDouble(base + ".value", 1.0)), "",
                    Icons.click("ЛКМ", "Право"), Icons.click("ПКМ", "Множитель"), Icons.click("Q", "Удалить"))), (who, click) -> {
                switch (click) {
                    case LEFT -> kit.ask(who, "Введите право для множителя " + id, text -> {
                        set(who, base + ".permission", text);
                        openMultipliers(who, 0);
                    }, () -> openMultipliers(who, 0));
                    case RIGHT -> kit.ask(who, "Введите множитель (например 1.25)", text -> {
                        try {
                            set(who, base + ".value", Math.max(1.0, Double.parseDouble(text.replace(',', '.'))));
                        } catch (NumberFormatException failure) {
                            kit.fail(who, "&cНужно число.");
                        }
                        openMultipliers(who, 0);
                    }, () -> openMultipliers(who, 0));
                    case DROP, CONTROL_DROP -> {
                        set(who, base, null);
                        renderMultipliers(holder, who);
                    }
                    default -> {
                    }
                }
            });
        }
        holder.set(46, kit.back("К настройкам"), (who, click) -> {
            kit.click(who);
            open(who);
        });
        holder.set(49, Icons.head(SellerDesign.PURCHASE, Icons.ACCENT + "Новый множитель", "",
                Icons.click("ЛКМ", "Добавить")), (who, click) -> kit.ask(who, "Введите название группы, например vip", text -> {
            String id = text.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "");
            if (id.isEmpty() || plugin.getConfig().contains("multipliers." + id)) {
                kit.fail(who, "&cНазвание пустое или уже занято.");
            } else {
                set(who, "multipliers." + id + ".permission", "pnseller.multiplier." + id);
                set(who, "multipliers." + id + ".value", 1.1);
            }
            openMultipliers(who, 0);
        }, () -> openMultipliers(who, 0)));
        holder.fillEmpty(kit.filler(), 45, 53);
    }

    // ------------------------------------------------------------------ boosters

    void openBoosters(Player player, int page) {
        SellerHolder holder = kit.create(54, "&0Бустеры");
        holder.page = page;
        renderBoosters(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    /** Reads "x minutes", for example "1.5 30"; {@code null} when it is not two numbers. */
    private static double[] parseBooster(String text) {
        String[] parts = text.trim().replace(',', '.').split("\\s+");
        if (parts.length != 2) return null;
        try {
            double multiplier = Double.parseDouble(parts[0]);
            double minutes = Double.parseDouble(parts[1]);
            if (multiplier <= 1.0 || minutes <= 0.0 || minutes > 100_000.0) return null;
            return new double[]{multiplier, minutes};
        } catch (NumberFormatException failure) {
            return null;
        }
    }

    private void renderBoosters(SellerHolder holder, Player player) {
        holder.clear();
        var progression = plugin.getProgression();
        boolean global = progression.globalBooster() > 1.0;
        holder.set(4, Icons.head(SellerDesign.REWARD_COINS, Icons.ACCENT + "Бустер для всех", EditorKit.join(
                Icons.row("Сейчас", global ? "x" + EditorKit.number(progression.globalBooster()) + ", осталось "
                        + TimeText.format(progression.globalBoosterLeftMillis()) : "нет"), "",
                Icons.click("ЛКМ", "Включить"), Icons.click("ПКМ", "Сбросить")).toArray(String[]::new)), (who, click) -> {
            if (click == ClickType.RIGHT) {
                plugin.getStats().setGlobalBooster(1.0, 0L);
                kit.click(who);
                renderBoosters(holder, who);
                return;
            }
            kit.ask(who, "Введите множитель и минуты через пробел, например: 1.5 30", text -> {
                double[] parsed = parseBooster(text);
                if (parsed == null) {
                    kit.fail(who, "&cНужно два числа: множитель больше 1 и минуты.");
                } else {
                    plugin.getStats().setGlobalBooster(parsed[0], System.currentTimeMillis() + (long) (parsed[1] * 60_000L));
                    plugin.getServer().broadcastMessage(plugin.getMessages().text("booster-global",
                            "multiplier", EditorKit.number(parsed[0]), "minutes", EditorKit.number(parsed[1])));
                    kit.ok(who);
                }
                openBoosters(who, holder.page);
            }, () -> openBoosters(who, holder.page));
        });

        List<Player> online = new ArrayList<>(plugin.getServer().getOnlinePlayers());
        int pages = Math.max(1, (online.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        holder.page = Math.min(Math.max(0, holder.page), pages - 1);
        int first = holder.page * PAGE_SIZE;
        for (int i = first; i < Math.min(online.size(), first + PAGE_SIZE); i++) {
            Player target = online.get(i);
            double current = progression.personalBooster(target.getUniqueId());
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            if (head.getItemMeta() instanceof SkullMeta meta) {
                meta.setOwningPlayer(target);
                head.setItemMeta(meta);
            }
            holder.set(9 + i - first, Icons.decorate(head, Icons.ACCENT + target.getName(), List.of("",
                    " " + Icons.TEXT + "Бустер: " + Icons.VALUE + (current > 1.0 ? "x" + EditorKit.number(current) + ", "
                            + TimeText.format(progression.personalBoosterLeftMillis(target.getUniqueId())) : "нет"), "",
                    Icons.click("ЛКМ", "Выдать бустер"), Icons.click("ПКМ", "Сбросить"))), (who, click) -> {
                if (click == ClickType.RIGHT) {
                    plugin.getStats().setPersonalBooster(target.getUniqueId(), target.getName(), 1.0, 0L);
                    kit.click(who);
                    renderBoosters(holder, who);
                    return;
                }
                kit.ask(who, "Введите множитель и минуты для " + target.getName() + ", например: 2 60", text -> {
                    double[] parsed = parseBooster(text);
                    if (parsed == null) {
                        kit.fail(who, "&cНужно два числа: множитель больше 1 и минуты.");
                    } else {
                        plugin.getStats().setPersonalBooster(target.getUniqueId(), target.getName(), parsed[0],
                                System.currentTimeMillis() + (long) (parsed[1] * 60_000L));
                        target.sendMessage(plugin.getMessages().text("booster-received",
                                "multiplier", EditorKit.number(parsed[0]), "minutes", EditorKit.number(parsed[1])));
                        kit.ok(who);
                    }
                    openBoosters(who, holder.page);
                }, () -> openBoosters(who, holder.page));
            });
        }
        if (holder.page > 0) holder.set(45, kit.page(false, holder.page, pages), (who, click) -> {
            holder.page--;
            renderBoosters(holder, who);
        });
        if (holder.page < pages - 1) holder.set(53, kit.page(true, holder.page + 2, pages), (who, click) -> {
            holder.page++;
            renderBoosters(holder, who);
        });
        holder.set(46, kit.back("К настройкам"), (who, click) -> {
            kit.click(who);
            open(who);
        });
        holder.fillEmpty(kit.filler(), 45, 53);
    }
}
