package ru.privatenull.pnseller;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.pnfolder.pnlibrary.bukkit.bootstrap.PnLibraryBootstrap;
import ru.privatenull.pnseller.bootstrap.PnLibraryLifecycleListener;
import ru.privatenull.pnseller.command.SellerCommand;
import ru.privatenull.pnseller.config.Texts;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.MenuService;
import ru.privatenull.pnseller.integration.DeferredRuntimeData;
import ru.privatenull.pnseller.integration.PnLibraryRuntime;
import ru.privatenull.pnseller.integration.PnRuntime;
import ru.privatenull.pnseller.integration.SellerRuntimeData;
import ru.privatenull.pnseller.listener.MenuListener;
import ru.privatenull.pnseller.catalog.ItemCatalog;
import ru.privatenull.pnseller.progress.Progression;
import ru.privatenull.pnseller.seller.SellerBook;
import ru.privatenull.pnseller.seller.TemplateLibrary;
import ru.privatenull.pnseller.shop.ItemSource;
import ru.privatenull.pnseller.shop.SellService;
import ru.privatenull.pnseller.support.ServerVersion;
import ru.privatenull.pnseller.shop.SellerRegistry;
import ru.privatenull.pnseller.stats.StatsService;
import ru.privatenull.pnseller.support.BukkitCompat;
import ru.privatenull.pnseller.support.economy.EconomyService;
import ru.privatenull.pnseller.support.economy.MoneyFormat;
import ru.privatenull.pnseller.support.economy.MoneyText;
import ru.privatenull.pnseller.support.gui.GuiAnimationProfile;
import ru.privatenull.pnseller.support.gui.GuiOpenAnimationService;
import ru.privatenull.pnseller.support.gui.GuiUpdateService;
import ru.privatenull.pnseller.support.localization.ItemLocalization;
import ru.privatenull.pnseller.support.localization.MinecraftLocale;
import ru.privatenull.pnseller.support.task.PluginTasks;

import java.io.File;
import java.util.logging.Level;

public final class PnSellerPlugin extends JavaPlugin {

    private static final String[] EXAMPLE_SELLERS = {"sellers/main.yml", "sellers/deposit.yml", "sellers/hub.yml"};
    private static final String[] EXAMPLE_CATEGORIES = {"categories/ores.yml", "categories/farm.yml", "categories/mobs.yml"};

    private final PluginTasks tasks = new PluginTasks(this);
    private final Texts messages = new Texts(this, "messages.yml");
    private final Texts gui = new Texts(this, "gui.yml");
    private boolean pnLibraryReady;
    private PnRuntime pnRuntime;
    private DeferredRuntimeData runtimeData;
    private EconomyService economies;
    private SellerRegistry registry;
    private SellerBook sellers;
    private TemplateLibrary templates;
    private ItemCatalog catalog;
    private Progression progression;
    private StatsService stats;
    private ru.privatenull.pnseller.shop.MarketService market;
    private ru.privatenull.pnseller.shop.ServerLimits limits;
    private ru.privatenull.pnseller.quest.Quests quests;
    private SellService sells;
    private MenuService menus;
    private GuiUpdateService guiUpdates;
    private GuiOpenAnimationService guiAnimations;
    private ItemLocalization itemLocalization;

    @Override
    public void onLoad() {
        try {
            pnLibraryReady = PnLibraryBootstrap.ensureInstalled(this, PnLibraryRuntime.MINIMUM_VERSION);
        } catch (Throwable failure) {
            getLogger().log(Level.SEVERE,
                    "Не удалось автоматически подготовить pnLibrary. pnSeller не будет запущен.", failure);
        }
    }

    @Override
    public void onEnable() {
        if (!pnLibraryReady) {
            getLogger().severe("pnLibrary не подготовлена: проверьте доступ к GitHub и ошибку загрузки выше.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        try {
            pnRuntime = PnLibraryRuntime.connect(this);
        } catch (Throwable failure) {
            getLogger().log(Level.SEVERE, "pnLibrary не удалось включить или подключить к pnSeller.", failure);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(new PnLibraryLifecycleListener(this), this);

        saveDefaultConfig();
        reloadConfig();
        Icons.setTexturedHeads(getConfig().getBoolean("gui.textured-heads", true));
        catalog = ItemCatalog.forServer(ServerVersion.current());
        getLogger().info("Minecraft " + ServerVersion.current() + ": каталог предметов знает "
                + catalog.knownCount() + " материалов с ограничением по версии.");
        installExamples();

        // Registered before anything is scheduled: pnLibrary's task scope serves every task from here on.
        runtimeData = new DeferredRuntimeData(getDescription().getVersion());
        pnRuntime.register(runtimeData);
        tasks.bind(pnRuntime.taskBackend());

        messages.reload();
        gui.reload();
        loadItemLocalization();
        economies = EconomyService.create(this);
        guiUpdates = GuiUpdateService.create(this);
        guiAnimations = new GuiOpenAnimationService(this, guiUpdates);

        registry = new SellerRegistry(this, catalog);
        registry.reload();
        sellers = new SellerBook(this);
        sellers.reload();
        templates = new TemplateLibrary(this);
        templates.installDefaults();
        templates.reload();
        progression = new Progression(this);
        progression.reload();
        progression.rotateDemand();
        stats = new StatsService(this);
        stats.load();
        market = new ru.privatenull.pnseller.shop.MarketService(this);
        market.load();
        limits = new ru.privatenull.pnseller.shop.ServerLimits(this);
        limits.load();
        quests = new ru.privatenull.pnseller.quest.Quests(this);
        quests.load();
        quests.loadData();
        sells = new SellService(this);
        menus = new MenuService(this);

        var command = getCommand("pnseller");
        if (command == null) throw new IllegalStateException("Команда pnseller отсутствует в plugin.yml");
        var executor = new SellerCommand(this);
        command.setExecutor(executor);
        var questCommand = getCommand("pnquests");
        if (questCommand == null) throw new IllegalStateException("Команда pnquests отсутствует в plugin.yml");
        questCommand.setExecutor(new ru.privatenull.pnseller.command.QuestCommand(this));
        getServer().getPluginManager().registerEvents(new MenuListener(this), this);

        long interval = Math.max(30L, getConfig().getLong("stats.save-interval-seconds", 300L)) * 20L;
        tasks.timer(interval, interval, () -> {
            stats.save(false);
            market.save();
            limits.save();
            quests.save(false);
        });
        long refresh = Math.max(2L, getConfig().getLong("gui.refresh-ticks", 10L));
        tasks.timer(refresh, refresh, () -> menus.shop().refreshOpen());
        long demandTicks = Math.max(1L, getConfig().getLong("demand.rotate-minutes", 60L)) * 60L * 20L;
        tasks.timer(demandTicks, demandTicks, () -> progression.rotateDemand());
        long autoTicks = Math.max(1L, getConfig().getLong("auto-sell.interval-seconds", 10L)) * 20L;
        tasks.timer(autoTicks, autoTicks, this::runAutoSell);

        runtimeData.set(new SellerRuntimeData(this));
        pnRuntime.started(registry.all().size(), registry.productCount());
        applyLibraryTranslations();
    }

    @Override
    public void onDisable() {
        if (menus != null) menus.closeAll();
        if (guiAnimations != null) guiAnimations.shutdown();
        if (guiUpdates != null) guiUpdates.close();
        if (stats != null) stats.save(true);
        if (market != null) market.save();
        if (limits != null) limits.save();
        if (quests != null) quests.save(true);
        PnRuntime closingRuntime = pnRuntime;
        if (closingRuntime != null) closingRuntime.stopped();
        pnRuntime = null;
        tasks.bind(null);
        if (closingRuntime != null) {
            try {
                closingRuntime.close();
            } catch (Exception exception) {
                getLogger().log(Level.WARNING, "Не удалось корректно закрыть контекст pnLibrary", exception);
            }
        }
    }

    /** Re-reads config.yml, messages, gui and the categories from disk; open menus are closed. */
    public boolean reloadAll() {
        try {
            reloadConfig();
            Icons.setTexturedHeads(getConfig().getBoolean("gui.textured-heads", true));
            messages.reload();
            gui.reload();
            loadItemLocalization();
            applyLibraryTranslations();
            economies.refresh();
            if (menus != null) menus.closeAll();
            sellers.reload();
            templates.reload();
            progression.reload();
            boolean loaded = registry.reload();
            quests.load();
            progression.rotateDemand();
            return loaded;
        } catch (RuntimeException failure) {
            getLogger().log(Level.WARNING, "Перезагрузка pnSeller не удалась", failure);
            return false;
        }
    }

    // ------------------------------------------------------------------ services

    public PluginTasks tasks() {
        return tasks;
    }

    public ru.privatenull.pnseller.quest.Quests getQuests() {
        return quests;
    }

    public Texts getMessages() {
        return messages;
    }

    public Texts getGui() {
        return gui;
    }

    public EconomyService getEconomies() {
        return economies;
    }

    public SellerRegistry getRegistry() {
        return registry;
    }

    public SellerBook getSellers() {
        return sellers;
    }

    public TemplateLibrary getTemplates() {
        return templates;
    }

    public ItemCatalog getCatalog() {
        return catalog;
    }

    public Progression getProgression() {
        return progression;
    }

    /** Turns the player's automatic selling on or off and tells them. */
    public void toggleAutoSell(Player player) {
        if (!player.hasPermission("pnseller.auto")) {
            player.sendMessage(messages.text("no-permission"));
            return;
        }
        boolean enable = !stats.autoSell(player.getUniqueId());
        stats.setAutoSell(player.getUniqueId(), player.getName(), enable);
        player.sendMessage(messages.text(enable ? "auto-on" : "auto-off"));
    }

    /** Sells everything sellable for players with automatic selling on; runs quietly except for one summary line. */
    private void runAutoSell() {
        for (java.util.UUID id : stats.autoSellers()) {
            Player player = getServer().getPlayer(id);
            if (player == null || !player.isOnline() || !player.hasPermission("pnseller.auto")) continue;
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof ru.privatenull.pnseller.gui.SellerHolder) continue;
            SellService.Batch batch = sells.sellAll(player, registry.visibleTo(player), ItemSource.ofPlayer(player));
            if (!batch.sold()) continue;
            StringBuilder totals = new StringBuilder();
            batch.totals().forEach((currency, total) -> {
                if (totals.length() > 0) totals.append("&7, ");
                totals.append(formatMoney(currency, total));
            });
            player.sendMessage(messages.text("auto-sold", "items", String.valueOf(batch.items()), "total", totals.toString()));
        }
    }

    public ru.privatenull.pnseller.shop.ServerLimits getLimits() {
        return limits;
    }

    public ru.privatenull.pnseller.shop.MarketService getMarket() {
        return market;
    }

    public StatsService getStats() {
        return stats;
    }

    public SellService getSells() {
        return sells;
    }

    public MenuService getMenus() {
        return menus;
    }

    public ItemLocalization getItemLocalization() {
        return itemLocalization;
    }

    public GuiUpdateService getGuiUpdates() {
        return guiUpdates;
    }

    public GuiOpenAnimationService getGuiAnimations() {
        return guiAnimations;
    }

    /** Opens a menu with the smooth reveal animation from pnLibrary's GUI toolkit, or instantly when it is off. */
    public void openGui(Player player, Inventory inventory) {
        if (guiAnimations == null || !getConfig().getBoolean("gui.open-animation", true)) {
            player.openInventory(inventory);
            return;
        }
        guiAnimations.open(player, inventory, true, GuiAnimationProfile.standard(), -1);
    }

    public boolean isGuiAnimating(Player player) {
        return guiAnimations != null && guiAnimations.isAnimating(player);
    }

    /** False while the player is still inside the cooldown of {@code key}; used to stop click spam and macros. */
    public boolean acquireCooldown(Player player, String key, long millis) {
        return pnRuntime == null || pnRuntime.acquireCooldown(player.getUniqueId(), key, millis);
    }

    public void reportError(Throwable failure, String context) {
        if (pnRuntime != null) pnRuntime.reportError(failure, context);
    }

    public void checkUpdates() {
        if (pnRuntime != null) pnRuntime.checkUpdates();
    }

    public void downloadUpdate() {
        if (pnRuntime != null) pnRuntime.downloadUpdate();
    }

    public String updateStatus(String currentVersion) {
        return pnRuntime == null ? "&7проверяется" : pnRuntime.updateStatus(currentVersion);
    }

    // ------------------------------------------------------------------ helpers

    /**
     * An amount of money written with the symbol and template from {@code currency.<id>} in config.yml, or the way
     * the economy plugin writes it when {@code currency.use-economy-format} is on.
     */
    public String formatMoney(String currencyId, double amount) {
        if (getConfig().getBoolean("currency.use-economy-format", false)) {
            String text = economies.find(currencyId).format(amount);
            return getConfig().getBoolean("features.whole-numbers", true) ? MoneyText.stripZeroFraction(text) : text;
        }
        String path = "currency." + currencyId;
        boolean points = currencyId.equals("playerpoints");
        return MoneyFormat.format(
                getConfig().getString(path + ".format", points ? "{amount} {symbol}" : "{symbol}{amount}"),
                getConfig().getString(path + ".symbol", points ? "поинтов" : "$"),
                amount,
                getConfig().getString("currency.thousands-separator", ","));
    }

    public String itemName(ItemStack item) {
        return itemLocalization == null ? item.getType().name() : itemLocalization.getPlainName(item);
    }

    /** Plays the sound configured under {@code sounds.<key>}; an empty value or disabled sounds play nothing. */
    public void playSound(Player player, String key) {
        if (!getConfig().getBoolean("sounds.enabled", true)) return;
        String name = getConfig().getString("sounds." + key, "");
        if (name == null || name.isBlank()) return;
        float volume = (float) getConfig().getDouble("sounds.volume", 0.6);
        BukkitCompat.SoundCompat.play(player, new String[]{name.trim()}, volume, 1.0f);
    }

    /** Copies the example sellers and categories on the first start; categories are cut down to this Minecraft version. */
    private void installExamples() {
        File sellersDirectory = new File(getDataFolder(), "sellers");
        if (!sellersDirectory.exists()) {
            for (String resource : EXAMPLE_SELLERS) saveResource(resource, false);
        }
        File directory = new File(getDataFolder(), "categories");
        if (directory.exists()) return;
        for (String resource : EXAMPLE_CATEGORIES) {
            saveResource(resource, false);
            filterForVersion(new File(getDataFolder(), resource));
        }
    }

    /** Removes products from a freshly copied category file whose item does not exist in this version. */
    private void filterForVersion(File file) {
        var yaml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        var products = yaml.getConfigurationSection("products");
        if (products == null) return;
        boolean changed = false;
        for (String id : products.getKeys(false)) {
            String material = products.getString(id + ".item.material", "");
            if (!catalog.available(material) || !catalog.inRange(products.getString(id + ".since"), products.getString(id + ".until"))) {
                products.set(id, null);
                changed = true;
            }
        }
        if (changed) ru.privatenull.pnseller.support.config.AtomicYamlStore.save(yaml, file, getLogger());
    }

    private void loadItemLocalization() {
        String configured = getConfig().getString("localization.locale", "ru_ru");
        try {
            itemLocalization = ItemLocalization.load(configured);
        } catch (IllegalArgumentException exception) {
            getLogger().warning("Неизвестная локализация предметов '" + configured + "', используется ru_ru.");
            itemLocalization = ItemLocalization.load(MinecraftLocale.RU_RU);
        }
    }

    /** Refines the bundled item names with pnLibrary's table for this server version; failures keep the bundled names. */
    private void applyLibraryTranslations() {
        ItemLocalization target = itemLocalization;
        if (pnRuntime == null || target == null) return;
        pnRuntime.loadTranslations(getServer().getBukkitVersion(), target.locale().id(), target::overlay);
    }
}
