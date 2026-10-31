package ru.privatenull.pnseller.shop;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.support.config.AtomicYamlStore;

import java.io.File;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The price market (optional, {@code market.enabled}): every sale of a product adds pressure that lowers its price for
 * everybody; the pressure fades by itself, so a price recovers while nobody sells it.
 */
public final class MarketService {

    private static final class Entry {
        double pressure;
        long updated;

        Entry(double pressure, long updated) {
            this.pressure = pressure;
            this.updated = updated;
        }
    }

    private final PnSellerPlugin plugin;
    private final File file;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public MarketService(PnSellerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "market.yml");
    }

    public boolean enabled() {
        return plugin.getConfig().getBoolean("market.enabled", false);
    }

    private double sensitivity() {
        return Math.max(1.0, plugin.getConfig().getDouble("market.sensitivity", 2048.0));
    }

    private double recovery() {
        return Math.max(0.0, plugin.getConfig().getDouble("market.recovery-per-hour", 512.0));
    }

    private double floor() {
        return Math.max(0.05, Math.min(1.0, plugin.getConfig().getDouble("market.min-factor", 0.4)));
    }

    private double pressure(String key, long now) {
        Entry entry = entries.get(key);
        if (entry == null) return 0.0;
        synchronized (entry) {
            entry.pressure = MarketMath.decayed(entry.pressure, now - entry.updated, recovery());
            entry.updated = now;
            return entry.pressure;
        }
    }

    /** Price factor of a product right now: 1.0 when the market is off or nobody sells it. */
    public double factor(String key) {
        if (!enabled()) return 1.0;
        return MarketMath.factor(pressure(key, System.currentTimeMillis()), sensitivity(), floor());
    }

    /** Minutes until the price of the product is back to normal. */
    public long minutesToRecover(String key) {
        if (!enabled()) return 0L;
        return MarketMath.minutesToRecover(pressure(key, System.currentTimeMillis()), recovery());
    }

    public void record(String key, int amount) {
        if (!enabled() || amount <= 0) return;
        long now = System.currentTimeMillis();
        double current = pressure(key, now);
        entries.computeIfAbsent(key, k -> new Entry(0.0, now));
        Entry entry = entries.get(key);
        synchronized (entry) {
            entry.pressure = current + amount;
            entry.updated = now;
        }
    }

    public void load() {
        entries.clear();
        if (!file.isFile()) return;
        ConfigurationSection section = YamlConfiguration.loadConfiguration(file).getConfigurationSection("pressure");
        if (section == null) return;
        long now = System.currentTimeMillis();
        for (String key : section.getKeys(false)) {
            double value = section.getDouble(key + ".value", 0.0);
            long updated = section.getLong(key + ".updated", now);
            if (value > 0.0) entries.put(key.replace('|', '/'), new Entry(value, updated));
        }
    }

    public void save() {
        if (entries.isEmpty() && !file.isFile()) return;
        YamlConfiguration yaml = new YamlConfiguration();
        long now = System.currentTimeMillis();
        for (String key : entries.keySet()) {
            double value = pressure(key, now);
            if (value <= 0.5) {
                entries.remove(key);
                continue;
            }
            String path = "pressure." + key.replace('/', '|');
            yaml.set(path + ".value", Math.round(value * 10.0) / 10.0);
            yaml.set(path + ".updated", now);
        }
        AtomicYamlStore.save(yaml, file, plugin.getLogger());
    }
}
