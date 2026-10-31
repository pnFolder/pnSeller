package ru.privatenull.pnseller.progress;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.shop.PriceMath;
import ru.privatenull.pnseller.stats.PlayerStats;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Everything that changes what a sale pays: permission multipliers, buyer levels, personal and global boosters
 * and the rotating "high demand" products.
 */
public final class Progression {

    private final PnSellerPlugin plugin;
    private final Random random = new Random();
    private volatile List<Level> levels = List.of(new Level("Новичок", 0L, 1.0));
    private volatile Set<String> demand = Set.of();

    public Progression(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload() {
        List<Level> loaded = new ArrayList<>();
        for (Map<?, ?> entry : plugin.getConfig().getMapList("levels")) {
            String name = String.valueOf(entry.get("name"));
            long sold = number(entry.get("sold"), 0.0).longValue();
            double multiplier = number(entry.get("multiplier"), 1.0);
            loaded.add(new Level(name, sold, Math.max(0.0, multiplier)));
        }
        loaded.sort(Level.byThreshold());
        levels = loaded.isEmpty() ? List.of(new Level("Новичок", 0L, 1.0)) : List.copyOf(loaded);
    }

    private static Double number(Object value, double fallback) {
        if (value instanceof Number number) return number.doubleValue();
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    // ------------------------------------------------------------------ levels

    public List<Level> levels() {
        return levels;
    }

    public Level level(UUID playerId) {
        return Level.of(levels, plugin.getStats().soldItems(playerId));
    }

    /** The player's level as a 1-based number, so categories can ask for "level 3 or higher". */
    public int levelNumber(UUID playerId) {
        int index = levels.indexOf(level(playerId));
        return index < 0 ? 1 : index + 1;
    }

    public Level nextLevel(UUID playerId) {
        return Level.next(levels, level(playerId));
    }

    // ------------------------------------------------------------------ boosters

    /** Personal booster multiplier that is still running, 1.0 otherwise. */
    public double personalBooster(UUID playerId) {
        PlayerStats stats = plugin.getStats().peek(playerId);
        if (stats == null) return 1.0;
        synchronized (stats) {
            return stats.boosterActive(System.currentTimeMillis()) ? stats.boosterMultiplier() : 1.0;
        }
    }

    public long personalBoosterLeftMillis(UUID playerId) {
        PlayerStats stats = plugin.getStats().peek(playerId);
        if (stats == null) return 0L;
        synchronized (stats) {
            return Math.max(0L, stats.boosterUntil() - System.currentTimeMillis());
        }
    }

    public double globalBooster() {
        return plugin.getStats().globalBoosterActive(System.currentTimeMillis())
                ? plugin.getStats().globalBoosterMultiplier() : 1.0;
    }

    public long globalBoosterLeftMillis() {
        return Math.max(0L, plugin.getStats().globalBoosterUntil() - System.currentTimeMillis());
    }

    // ------------------------------------------------------------------ totals

    /** Permission multiplier x level x personal booster x global booster. */
    public double multiplier(Player player) {
        double permission = permissionMultiplier(player);
        return permission * level(player.getUniqueId()).multiplier()
                * personalBooster(player.getUniqueId()) * globalBooster();
    }

    private double permissionMultiplier(Player player) {
        Map<String, Double> byPermission = new LinkedHashMap<>();
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("multipliers");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                String permission = section.getString(id + ".permission", "");
                if (!permission.isBlank()) byPermission.put(permission, section.getDouble(id + ".value", 1.0));
            }
        }
        return PriceMath.bestMultiplier(byPermission, player::hasPermission);
    }

    // ------------------------------------------------------------------ demand

    public boolean demandEnabled() {
        return plugin.getConfig().getBoolean("demand.enabled", true);
    }

    public boolean isInDemand(String productKey) {
        return demandEnabled() && demand.contains(productKey);
    }

    /** Extra multiplier for a product that is in high demand right now. */
    public double demandFactor(String productKey) {
        return isInDemand(productKey) ? Math.max(1.0, plugin.getConfig().getDouble("demand.multiplier", 1.5)) : 1.0;
    }

    public Set<String> demandKeys() {
        return demand;
    }

    /** Picks new high-demand products at random from everything that is currently on sale. */
    public void rotateDemand() {
        if (!demandEnabled()) {
            demand = Set.of();
            return;
        }
        List<String> pool = new ArrayList<>();
        for (SellerCategory category : plugin.getRegistry().all()) {
            if (!category.enabled()) continue;
            for (SellerProduct product : category.products()) {
                if (product.enabled()) pool.add(category.id() + "/" + product.id());
            }
        }
        int count = Math.max(0, plugin.getConfig().getInt("demand.count", 3));
        Set<String> picked = ConcurrentHashMap.newKeySet();
        while (picked.size() < Math.min(count, pool.size())) picked.add(pool.get(random.nextInt(pool.size())));
        demand = Set.copyOf(picked);
    }
}
