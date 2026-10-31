package ru.privatenull.pnseller.shop;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import ru.privatenull.pnseller.catalog.ItemCatalog;
import ru.privatenull.pnseller.model.MatchMode;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.support.config.AtomicYamlStore;
import ru.privatenull.pnseller.support.item.ItemFactory;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

/** Loads and saves the categories from {@code plugins/pnSeller/categories/*.yml}. */
public final class SellerRegistry {

    private final JavaPlugin plugin;
    private final File directory;
    private final ItemCatalog catalog;
    private volatile Map<String, SellerCategory> categories = new LinkedHashMap<>();
    private int skippedByVersion;

    public SellerRegistry(JavaPlugin plugin, ItemCatalog catalog) {
        this.plugin = plugin;
        this.catalog = catalog;
        this.directory = new File(plugin.getDataFolder(), "categories");
    }

    /**
     * Reads every category file. A file that cannot be parsed is skipped with a warning;
     * the previous state is kept when the directory itself cannot be read.
     */
    public boolean reload() {
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase().endsWith(".yml"));
        if (files == null) {
            plugin.getLogger().warning("Папка категорий недоступна: " + directory);
            return false;
        }
        List<SellerCategory> loaded = new ArrayList<>();
        skippedByVersion = 0;
        for (File file : files) {
            try {
                SellerCategory category = read(file);
                if (category != null) loaded.add(category);
            } catch (RuntimeException failure) {
                plugin.getLogger().log(Level.WARNING, "Категория " + file.getName() + " не загружена", failure);
            }
        }
        loaded.sort(Comparator.comparingInt(SellerCategory::order).thenComparing(SellerCategory::id));
        Map<String, SellerCategory> next = new LinkedHashMap<>();
        for (SellerCategory category : loaded) next.put(category.id(), category);
        categories = next;
        if (skippedByVersion > 0) {
            plugin.getLogger().info("Версия сервера " + catalog.server() + ": пропущено товаров, которых в ней нет: "
                    + skippedByVersion + ". Остальные загружены.");
        }
        return true;
    }

    /** Products left out of the last load because their item does not exist in this Minecraft version. */
    public int skippedByVersion() {
        return skippedByVersion;
    }

    private SellerCategory read(File file) {
        String name = file.getName();
        String id = SellerCategory.normalizeId(name.substring(0, name.length() - 4));
        if (!SellerCategory.isValidId(id)) {
            plugin.getLogger().warning("Пропущен файл " + name + ": ID категории должен состоять из a-z, 0-9, _ и -.");
            return null;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection iconSection = yaml.getConfigurationSection("icon");
        ItemStack icon = iconSection == null ? null : ItemFactory.fromSection(iconSection);
        if (!ItemFactory.isRealItem(icon)) icon = new ItemStack(Material.CHEST);
        SellerCategory category = new SellerCategory(id, yaml.getString("display-name", "&f" + id), icon);
        category.setLore(yaml.getStringList("lore"));
        category.setEnabled(yaml.getBoolean("enabled", true));
        category.setPermission(yaml.getString("permission", ""));
        category.setOrder(yaml.getInt("order", 0));
        category.setMinLevel(yaml.getInt("min-level", 0));

        ConfigurationSection products = yaml.getConfigurationSection("products");
        if (products != null) {
            for (String productId : products.getKeys(false)) {
                ConfigurationSection section = products.getConfigurationSection(productId);
                if (!productId.matches("[^\\s./|]+")) {
                    plugin.getLogger().warning("Товар " + id + "/" + productId + " пропущен: id не должен содержать пробелы и . / |");
                    continue;
                }
                SellerProduct product = section == null ? null : readProduct(id, productId, section);
                if (product != null) category.add(product);
            }
        }
        return category;
    }

    private SellerProduct readProduct(String categoryId, String productId, ConfigurationSection section) {
        ConfigurationSection itemSection = section.getConfigurationSection("item");
        if (itemSection != null && itemSection.getString("base64") == null) {
            String material = itemSection.getString("material", "");
            if (!catalog.available(material)) {
                plugin.getLogger().fine("Товар " + categoryId + "/" + productId + " пропущен: " + material
                        + " нет в версии " + catalog.server());
                skippedByVersion++;
                return null;
            }
        }
        if (!catalog.inRange(section.getString("since"), section.getString("until"))) {
            skippedByVersion++;
            return null;
        }
        ItemStack item = itemSection == null ? null : ItemFactory.fromSection(itemSection);
        if (!ItemFactory.isRealItem(item)) {
            plugin.getLogger().warning("Товар " + categoryId + "/" + productId + " пропущен: не задан предмет.");
            return null;
        }
        SellerProduct product = new SellerProduct(productId, item);
        product.setPrice(section.getDouble("price", 1.0));
        product.setCurrency(section.getString("currency", "vault"));
        product.setMatch(MatchMode.parse(section.getString("match", "MATERIAL")));
        product.setEnabled(section.getBoolean("enabled", true));
        product.setDailyLimit(section.getInt("daily-limit", SellerProduct.NO_LIMIT));
        product.setServerLimit(section.getInt("server-limit", 0));
        product.setCommands(section.getStringList("commands"));
        product.setSince(section.getString("since", ""));
        product.setUntil(section.getString("until", ""));
        return product;
    }

    public boolean save(SellerCategory category) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("display-name", category.displayName());
        yaml.set("enabled", category.enabled());
        yaml.set("order", category.order());
        yaml.set("permission", category.permission());
        if (category.minLevel() > 0) yaml.set("min-level", category.minLevel());
        if (!category.lore().isEmpty()) yaml.set("lore", category.lore());
        ItemFactory.writeExactItem(yaml, "icon", category.icon());
        ConfigurationSection products = yaml.createSection("products");
        for (SellerProduct product : category.products()) {
            ConfigurationSection section = products.createSection(product.id());
            ItemFactory.writeExactItem(section, "item", product.item());
            section.set("price", product.price());
            section.set("currency", product.currency());
            section.set("match", product.match().name());
            section.set("enabled", product.enabled());
            section.set("daily-limit", product.dailyLimit());
            if (product.serverLimit() > 0) section.set("server-limit", product.serverLimit());
            if (!product.commands().isEmpty()) section.set("commands", product.commands());
            if (!product.since().isEmpty()) section.set("since", product.since());
            if (!product.until().isEmpty()) section.set("until", product.until());
        }
        return AtomicYamlStore.save(yaml, file(category.id()), plugin.getLogger());
    }

    private File file(String id) {
        return new File(directory, id + ".yml");
    }

    public List<SellerCategory> all() {
        return List.copyOf(categories.values());
    }

    public List<SellerCategory> visibleTo(org.bukkit.permissions.Permissible who) {
        List<SellerCategory> visible = new ArrayList<>();
        for (SellerCategory category : categories.values()) if (category.visibleTo(who)) visible.add(category);
        return visible;
    }

    public SellerCategory category(String id) {
        return id == null ? null : categories.get(id);
    }

    public int productCount() {
        int total = 0;
        for (SellerCategory category : categories.values()) total += category.products().size();
        return total;
    }

    /** Creates and saves an empty category at the end of the tab bar; {@code null} when the id is taken or invalid. */
    public SellerCategory create(String rawId, String displayName, ItemStack icon) {
        String id = SellerCategory.normalizeId(rawId);
        if (!SellerCategory.isValidId(id) || categories.containsKey(id)) return null;
        SellerCategory category = new SellerCategory(id, displayName, icon);
        category.setOrder(categories.values().stream().mapToInt(SellerCategory::order).max().orElse(-1) + 1);
        if (!save(category)) return null;
        Map<String, SellerCategory> next = new LinkedHashMap<>(categories);
        next.put(id, category);
        categories = next;
        return category;
    }

    public boolean delete(String id) {
        SellerCategory category = categories.get(id);
        if (category == null) return false;
        File target = file(id);
        if (target.exists() && !target.delete()) return false;
        Map<String, SellerCategory> next = new LinkedHashMap<>(categories);
        next.remove(id);
        categories = next;
        return true;
    }

    /** Moves a category by {@code delta} positions in the tab bar and saves the changed orders. */
    public boolean move(String id, int delta) {
        List<SellerCategory> list = new ArrayList<>(categories.values());
        int from = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id().equals(id)) from = i;
        int to = from + delta;
        if (from < 0 || to < 0 || to >= list.size() || from == to) return false;
        list.add(to, list.remove(from));
        Map<String, SellerCategory> next = new LinkedHashMap<>();
        for (int i = 0; i < list.size(); i++) {
            SellerCategory category = list.get(i);
            boolean changed = category.order() != i;
            category.setOrder(i);
            next.put(category.id(), category);
            if (changed) save(category);
        }
        categories = next;
        return true;
    }
}
