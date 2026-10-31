package ru.privatenull.pnseller.shop;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.support.economy.EconomyService;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Daily orders ("sell 200 wheat today, get a x1.5 bonus") and sets ("sell five different things"): both are one
 * order with one or more requirements. Progress is what the player sold today; the reward is paid once per day,
 * the moment the last requirement is met.
 */
public final class Orders {

    /** One requirement: {@code amount} items of the product {@code key} ("category/product"). */
    public record Need(String key, int amount) {
    }

    public record Order(String id, String name, Material icon, List<Need> needs, double bonus, String currency,
                        double money, List<String> commands) {
        /** True for a set (several different products), false for a plain order. */
        public boolean set() {
            return needs.size() > 1;
        }
    }

    private final PnSellerPlugin plugin;
    private final File file;
    private final Map<String, Order> orders = new LinkedHashMap<>();

    public Orders(PnSellerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "orders.yml");
    }

    public void load() {
        if (!file.isFile()) plugin.saveResource("orders.yml", false);
        orders.clear();
        ConfigurationSection section = YamlConfiguration.loadConfiguration(file).getConfigurationSection("orders");
        if (section == null) return;
        for (String id : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(id);
            if (entry == null || !entry.getBoolean("enabled", true)) continue;
            List<Need> needs = new ArrayList<>();
            ConfigurationSection need = entry.getConfigurationSection("need");
            if (need != null) for (String key : need.getKeys(false)) {
                int amount = need.getInt(key);
                if (amount > 0) needs.add(new Need(key, amount));
            }
            if (needs.isEmpty()) {
                plugin.getLogger().warning("Заказ " + id + " пропущен: в need нет ни одного товара.");
                continue;
            }
            Material icon = Material.matchMaterial(entry.getString("icon", "PAPER"));
            orders.put(id.toLowerCase(Locale.ROOT), new Order(id.toLowerCase(Locale.ROOT),
                    entry.getString("name", id), icon == null ? Material.PAPER : icon, List.copyOf(needs),
                    Math.max(1.0, entry.getDouble("bonus", 1.0)), entry.getString("reward.currency", "vault"),
                    Math.max(0.0, entry.getDouble("reward.money", 0.0)), entry.getStringList("reward.commands")));
        }
    }

    public List<Order> all() {
        return List.copyOf(orders.values());
    }

    public boolean isEmpty() {
        return orders.isEmpty();
    }

    /** The product a requirement points at, or {@code null} when it was deleted or renamed. */
    public SellerProduct product(Need need) {
        int slash = need.key().indexOf('/');
        if (slash <= 0) return null;
        SellerCategory category = plugin.getRegistry().category(need.key().substring(0, slash));
        return category == null ? null : category.product(need.key().substring(slash + 1));
    }

    public int progress(UUID player, Need need) {
        return Math.min(need.amount(), plugin.getStats().soldToday(player, need.key()));
    }

    public boolean complete(UUID player, Order order) {
        for (Need need : order.needs()) if (progress(player, need) < need.amount()) return false;
        return true;
    }

    public boolean claimed(UUID player, Order order) {
        return plugin.getStats().orderClaimed(player, order.id());
    }

    /** What the order pays right now: the bonus on top of what its products earned today, plus the fixed part. */
    public double reward(UUID player, Order order) {
        double earned = 0.0;
        for (Need need : order.needs()) earned += plugin.getStats().earnedToday(player, need.key());
        return Math.round(((order.bonus() - 1.0) * earned + order.money()) * 100.0) / 100.0;
    }

    /** Called after a sale: pays every order that this sale has just completed. */
    public void onSold(Player player, String productKey) {
        for (Order order : orders.values()) {
            boolean touched = false;
            for (Need need : order.needs()) if (need.key().equals(productKey)) touched = true;
            if (!touched || claimed(player.getUniqueId(), order) || !complete(player.getUniqueId(), order)) continue;
            plugin.getStats().markOrderClaimed(player.getUniqueId(), order.id());
            pay(player, order);
        }
    }

    private void pay(Player player, Order order) {
        double reward = reward(player.getUniqueId(), order);
        String paid = "";
        if (reward > 0.0) {
            EconomyService.Currency currency = plugin.getEconomies().find(order.currency());
            if (currency.available() && currency.supports(reward) && currency.deposit(player, reward)) {
                paid = plugin.formatMoney(order.currency(), reward);
            }
        }
        for (String command : order.commands()) {
            String line = command.startsWith("/") ? command.substring(1) : command;
            line = line.replace("{player}", player.getName()).replace("{order}", order.id());
            if (line.isBlank()) continue;
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line);
            } catch (RuntimeException failure) {
                plugin.getLogger().warning("Команда заказа " + order.id() + " не выполнена: " + failure.getMessage());
            }
        }
        player.sendMessage(plugin.getMessages().text("order-done", "order",
                order.name(), "reward", paid.isEmpty() ? "—" : paid));
        plugin.playSound(player, "sell");
    }

    /** True when every requirement of the order still points at an existing product. */
    public boolean valid(Order order) {
        for (Need need : order.needs()) if (product(need) == null) return false;
        return true;
    }

    /** Today's date, for callers that show a reset time. */
    public LocalDate today() {
        return LocalDate.now();
    }
}
