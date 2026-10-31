package ru.privatenull.pnseller.stats;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.support.config.AtomicYamlStore;

import java.io.File;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Per-player sales counters kept in memory and written to {@code stats.yml}. */
public final class StatsService {

    private final PnSellerPlugin plugin;
    private final File file;
    private final Map<UUID, PlayerStats> players = new ConcurrentHashMap<>();
    private final Object saveLock = new Object();
    private volatile boolean dirty;
    private volatile double globalMultiplier = 1.0;
    private volatile long globalUntil;

    public StatsService(PnSellerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats.yml");
    }

    public void load() {
        players.clear();
        if (!file.isFile()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        globalMultiplier = yaml.getDouble("global-booster.multiplier", 1.0);
        globalUntil = yaml.getLong("global-booster.until", 0L);
        ConfigurationSection section = yaml.getConfigurationSection("players");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            ConfigurationSection entry = section.getConfigurationSection(key);
            if (entry == null) continue;
            PlayerStats stats = new PlayerStats();
            stats.setName(entry.getString("name", ""));
            stats.setSoldItems(entry.getLong("sold-items"));
            ConfigurationSection earned = entry.getConfigurationSection("earned");
            if (earned != null) for (String currency : earned.getKeys(false)) {
                stats.earned().put(currency, earned.getDouble(currency));
            }
            Map<String, Integer> counters = new HashMap<>();
            ConfigurationSection today = entry.getConfigurationSection("today.counters");
            if (today != null) for (String product : today.getKeys(false)) counters.put(product, today.getInt(product));
            stats.restoreDay(entry.getString("today.date", ""), counters);
            ConfigurationSection earnedNow = entry.getConfigurationSection("today.earned");
            if (earnedNow != null) for (String product : earnedNow.getKeys(false)) {
                stats.todayEarned().put(product, earnedNow.getDouble(product));
            }
            stats.todayClaimed().addAll(entry.getStringList("today.claimed"));
            stats.setBooster(entry.getDouble("booster.multiplier", 1.0), entry.getLong("booster.until", 0L));
            stats.setAutoSell(entry.getBoolean("auto-sell", false));
            players.put(id, stats);
        }
    }

    public PlayerStats of(UUID id) {
        return players.computeIfAbsent(id, key -> new PlayerStats());
    }

    public PlayerStats peek(UUID id) {
        return players.get(id);
    }

    public void record(UUID id, String name, String productKey, String currency, int amount, double total) {
        PlayerStats stats = of(id);
        synchronized (stats) {
            stats.setName(name);
            stats.record(productKey, currency, amount, total, LocalDate.now());
        }
        dirty = true;
    }

    public int soldToday(UUID id, String productKey) {
        PlayerStats stats = players.get(id);
        if (stats == null) return 0;
        synchronized (stats) {
            return stats.soldToday(productKey, LocalDate.now());
        }
    }

    public double earnedToday(UUID id, String productKey) {
        PlayerStats stats = players.get(id);
        if (stats == null) return 0.0;
        synchronized (stats) {
            return stats.earnedToday(productKey, LocalDate.now());
        }
    }

    public boolean orderClaimed(UUID id, String orderId) {
        PlayerStats stats = players.get(id);
        if (stats == null) return false;
        synchronized (stats) {
            return stats.claimed(orderId, LocalDate.now());
        }
    }

    public void markOrderClaimed(UUID id, String orderId) {
        PlayerStats stats = of(id);
        synchronized (stats) {
            stats.rollDay(LocalDate.now());
            stats.todayClaimed().add(orderId);
        }
        dirty = true;
    }

    public long soldItems(UUID id) {
        PlayerStats stats = players.get(id);
        return stats == null ? 0L : stats.soldItems();
    }

    public double earned(UUID id, String currency) {
        PlayerStats stats = players.get(id);
        return stats == null ? 0.0 : stats.earned(currency);
    }

    public boolean globalBoosterActive(long now) {
        return globalMultiplier > 1.0 && globalUntil > now;
    }

    public double globalBoosterMultiplier() {
        return globalMultiplier;
    }

    public long globalBoosterUntil() {
        return globalUntil;
    }

    public void setGlobalBooster(double multiplier, long untilMillis) {
        globalMultiplier = Math.max(1.0, multiplier);
        globalUntil = untilMillis;
        dirty = true;
    }

    public void setPersonalBooster(UUID id, String name, double multiplier, long untilMillis) {
        PlayerStats stats = of(id);
        synchronized (stats) {
            if (name != null && !name.isBlank()) stats.setName(name);
            if (multiplier > 1.0 && untilMillis > System.currentTimeMillis()) stats.setBooster(multiplier, untilMillis);
            else stats.clearBooster();
        }
        dirty = true;
    }

    public boolean autoSell(UUID id) {
        PlayerStats stats = players.get(id);
        return stats != null && stats.autoSell();
    }

    public void setAutoSell(UUID id, String name, boolean enabled) {
        PlayerStats stats = of(id);
        synchronized (stats) {
            if (name != null && !name.isBlank()) stats.setName(name);
            stats.setAutoSell(enabled);
        }
        dirty = true;
    }

    public java.util.List<UUID> autoSellers() {
        java.util.List<UUID> result = new java.util.ArrayList<>();
        for (Map.Entry<UUID, PlayerStats> entry : players.entrySet()) {
            if (entry.getValue().autoSell()) result.add(entry.getKey());
        }
        return result;
    }

    public int trackedPlayers() {
        return players.size();
    }

    /** Builds the snapshot on the calling thread and writes it asynchronously unless {@code blocking}. */
    public void save(boolean blocking) {
        if (!dirty && !blocking) return;
        dirty = false;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("global-booster.multiplier", globalMultiplier);
        yaml.set("global-booster.until", globalUntil);
        ConfigurationSection section = yaml.createSection("players");
        for (Map.Entry<UUID, PlayerStats> entry : players.entrySet()) {
            PlayerStats stats = entry.getValue();
            synchronized (stats) {
                ConfigurationSection target = section.createSection(entry.getKey().toString());
                target.set("name", stats.name());
                target.set("sold-items", stats.soldItems());
                ConfigurationSection earned = target.createSection("earned");
                stats.earned().forEach(earned::set);
                target.set("today.date", stats.day());
                ConfigurationSection counters = target.createSection("today.counters");
                stats.todayCounters().forEach(counters::set);
                ConfigurationSection earnedNow = target.createSection("today.earned");
                stats.todayEarned().forEach(earnedNow::set);
                target.set("today.claimed", new java.util.ArrayList<>(stats.todayClaimed()));
                if (stats.boosterUntil() > System.currentTimeMillis()) {
                    target.set("booster.multiplier", stats.boosterMultiplier());
                    target.set("booster.until", stats.boosterUntil());
                }
                if (stats.autoSell()) target.set("auto-sell", true);
            }
        }
        Runnable write = () -> {
            synchronized (saveLock) {
                if (!AtomicYamlStore.save(yaml, file, plugin.getLogger())) dirty = true;
            }
        };
        if (blocking) write.run();
        else plugin.tasks().async(write);
    }
}
