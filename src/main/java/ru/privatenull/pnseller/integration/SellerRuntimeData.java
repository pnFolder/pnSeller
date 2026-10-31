package ru.privatenull.pnseller.integration;

import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Answers placeholders and the support report from the registry and the in-memory statistics. */
public final class SellerRuntimeData implements RuntimeData {

    private final PnSellerPlugin plugin;

    public SellerRuntimeData(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public long soldItems(UUID playerId) {
        return playerId == null ? 0L : plugin.getStats().soldItems(playerId);
    }

    @Override
    public String earned(UUID playerId, String currency) {
        if (playerId == null || currency == null) return "0";
        double value = plugin.getStats().earned(playerId, currency.toLowerCase(Locale.ROOT));
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.US, "%.2f", value);
    }

    @Override
    public int categoryCount() {
        return plugin.getRegistry().all().size();
    }

    @Override
    public int productCount() {
        return plugin.getRegistry().productCount();
    }

    @Override
    public String version() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public Map<String, Object> diagnostics() {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("version", plugin.getDescription().getVersion());
        report.put("server", plugin.getServer().getVersion());
        report.put("minecraft", plugin.getServer().getBukkitVersion());
        report.put("java", System.getProperty("java.version"));
        for (String dependency : List.of("Vault", "PlayerPoints", "LuckPerms", "PlaceholderAPI")) {
            var found = plugin.getServer().getPluginManager().getPlugin(dependency);
            report.put("plugin." + dependency, found == null ? "not installed"
                    : found.getDescription().getVersion() + (found.isEnabled() ? "" : " (disabled)"));
        }
        report.put("trackedPlayers", plugin.getStats().trackedPlayers());
        List<String> categories = new ArrayList<>();
        for (SellerCategory category : plugin.getRegistry().all()) {
            long enabled = category.products().stream().filter(SellerProduct::enabled).count();
            categories.add(category.id() + ": products=" + category.products().size() + ", enabled=" + enabled
                    + ", visible=" + category.enabled());
        }
        report.put("categoryCount", categories.size());
        report.put("categories", categories);
        return report;
    }
}
