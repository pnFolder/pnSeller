package ru.privatenull.pnseller.shop;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.support.config.AtomicYamlStore;

import java.io.File;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Limits shared by the whole server, not by one player: a daily money budget per seller ("this buyer pays out
 * 300 000 a day") and a daily number of items per product ("only 100 apples a day"). Counters reset at midnight.
 */
public final class ServerLimits {

    private final PnSellerPlugin plugin;
    private final File file;
    private LocalDate day = LocalDate.now();
    private final Map<String, Double> spent = new HashMap<>();
    private final Map<String, Integer> sold = new HashMap<>();

    public ServerLimits(PnSellerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "limits.yml");
    }

    private void rollover() {
        LocalDate today = LocalDate.now();
        if (today.equals(day)) return;
        day = today;
        spent.clear();
        sold.clear();
    }

    /** Money the seller may still pay out today; infinite when it has no budget. */
    public synchronized double budgetLeft(Seller seller) {
        if (seller == null || seller.budget() <= 0.0) return Double.POSITIVE_INFINITY;
        rollover();
        return Math.max(0.0, seller.budget() - spent.getOrDefault(seller.id(), 0.0));
    }

    public synchronized double budgetSpent(String sellerId) {
        rollover();
        return spent.getOrDefault(sellerId, 0.0);
    }

    public synchronized void spend(Seller seller, double amount) {
        if (seller == null || seller.budget() <= 0.0 || amount <= 0.0) return;
        rollover();
        spent.merge(seller.id(), amount, Double::sum);
    }

    /** Items of a product the whole server may still sell today; {@link Integer#MAX_VALUE} without a limit. */
    public synchronized int productLeft(String productKey, int limit) {
        if (limit <= 0) return Integer.MAX_VALUE;
        rollover();
        return Math.max(0, limit - sold.getOrDefault(productKey, 0));
    }

    public synchronized void record(String productKey, int amount) {
        if (amount <= 0) return;
        rollover();
        sold.merge(productKey, amount, Integer::sum);
    }

    /** Starts today over: every budget is full again and every product limit is free. */
    public synchronized void reset() {
        rollover();
        spent.clear();
        sold.clear();
    }

    public synchronized void load() {
        spent.clear();
        sold.clear();
        if (!file.isFile()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String saved = yaml.getString("day", "");
        if (!saved.equals(LocalDate.now().toString())) return;
        day = LocalDate.now();
        ConfigurationSection budgets = yaml.getConfigurationSection("spent");
        if (budgets != null) for (String id : budgets.getKeys(false)) spent.put(id, budgets.getDouble(id));
        ConfigurationSection items = yaml.getConfigurationSection("sold");
        if (items != null) for (String key : items.getKeys(false)) sold.put(key.replace('|', '/'), items.getInt(key));
    }

    public synchronized void save() {
        rollover();
        if (spent.isEmpty() && sold.isEmpty() && !file.isFile()) return;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("day", day.toString());
        spent.forEach((id, value) -> yaml.set("spent." + id, Math.round(value * 100.0) / 100.0));
        sold.forEach((key, value) -> yaml.set("sold." + key.replace('/', '|'), value));
        AtomicYamlStore.save(yaml, file, plugin.getLogger());
    }
}
