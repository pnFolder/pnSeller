package ru.privatenull.pnseller.shop;

import ru.privatenull.pnseller.integration.Log;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.api.event.SellerSellEvent;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.support.economy.EconomyService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Takes items from a source (inventory or deposit menu) and pays for them. Always used from the server thread. */
public final class SellService {

    public enum Status {
        SOLD, NOTHING, DISABLED, NO_PERMISSION, CURRENCY_UNAVAILABLE, LIMIT_REACHED, SERVER_LIMIT, BUDGET_EMPTY, TOO_SMALL, CANCELLED, FAILED
    }

    public record Result(Status status, int amount, double total, String currency) {
        static Result of(Status status, String currency) {
            return new Result(status, 0, 0.0, currency);
        }

        public boolean sold() {
            return status == Status.SOLD;
        }
    }

    /** One product sold in a bulk sale: what the chat message lists. */
    public record Line(String item, int amount, double total, String currency) {
    }

    /** Outcome of a bulk sale: items sold, payout per currency and a line per product. */
    public record Batch(int items, Map<String, Double> totals, Status firstFailure, List<Line> lines) {
        public boolean sold() {
            return items > 0;
        }
    }

    private final PnSellerPlugin plugin;

    public SellService(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    public static String key(SellerCategory category, SellerProduct product) {
        return category.id() + "/" + product.id();
    }

    /** How many matching items the player carries in the main inventory. */
    public int count(Player player, SellerProduct product) {
        return ItemSource.ofPlayer(player).count(product);
    }

    /** Permission multiplier x level x boosters; see {@link ru.privatenull.pnseller.progress.Progression}. */
    public double multiplier(Player player) {
        return plugin.getProgression().multiplier(player);
    }

    public int remainingToday(Player player, SellerCategory category, SellerProduct product) {
        return PriceMath.remaining(product.dailyLimit(),
                plugin.getStats().soldToday(player.getUniqueId(), key(category, product)));
    }

    private double payout(Player player, SellerCategory category, SellerProduct product, int amount,
                          EconomyService.Currency currency) {
        String key = key(category, product);
        double demand = plugin.getProgression().demandFactor(key) * plugin.getMarket().factor(key);
        return PriceMath.total(product.price() * demand, amount, multiplier(player), !currency.supports(0.5));
    }

    public Result sell(Player player, SellerCategory category, SellerProduct product, int requested) {
        return sell(player, category, product, requested, ItemSource.ofPlayer(player));
    }

    /** Sells up to {@code requested} items of a product; a negative number means everything the source holds. */
    public Result sell(Player player, SellerCategory category, SellerProduct product, int requested,
                       ItemSource source) {
        return sell(player, category, product, requested, source, null);
    }

    /**
     * Same, for a sale made through {@code seller}: its daily budget (shared by the whole server) caps the payout,
     * and the product's server-wide daily limit caps the amount.
     */
    public Result sell(Player player, SellerCategory category, SellerProduct product, int requested,
                       ItemSource source, Seller seller) {
        String currencyId = product.currency();
        if (!category.enabled() || !product.enabled()) return Result.of(Status.DISABLED, currencyId);
        if (!category.visibleTo(player) || isLocked(player, category)) return Result.of(Status.NO_PERMISSION, currencyId);
        EconomyService.Currency currency = plugin.getEconomies().find(currencyId);
        if (!currency.available()) return Result.of(Status.CURRENCY_UNAVAILABLE, currencyId);

        int have = source.count(product);
        int amount = requested < 0 ? have : Math.min(requested, have);
        if (amount <= 0) return Result.of(Status.NOTHING, currencyId);
        int allowed = remainingToday(player, category, product);
        if (allowed <= 0) return Result.of(Status.LIMIT_REACHED, currencyId);
        amount = Math.min(amount, allowed);

        String productKey = key(category, product);
        int serverLeft = plugin.getLimits().productLeft(productKey, product.serverLimit());
        if (serverLeft <= 0) return Result.of(Status.SERVER_LIMIT, currencyId);
        amount = Math.min(amount, serverLeft);

        double total = payout(player, category, product, amount, currency);
        boolean budgeted = seller != null && seller.budget() > 0.0 && seller.budgetCurrency().equalsIgnoreCase(currencyId);
        if (budgeted) {
            double left = plugin.getLimits().budgetLeft(seller);
            if (left <= 0.0) return Result.of(Status.BUDGET_EMPTY, currencyId);
            if (total > left) {
                int fit = (int) Math.floor(amount * (left / total));
                while (fit > 0 && payout(player, category, product, fit, currency) > left) fit--;
                if (fit <= 0) return Result.of(Status.BUDGET_EMPTY, currencyId);
                amount = fit;
                total = payout(player, category, product, amount, currency);
            }
        }
        if (total <= 0.0 || !currency.supports(total)) return Result.of(Status.TOO_SMALL, currencyId);

        SellerSellEvent event = new SellerSellEvent(player, category, product, amount, total);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) return Result.of(Status.CANCELLED, currencyId);
        total = event.getTotal();
        if (total <= 0.0 || !currency.supports(total)) return Result.of(Status.TOO_SMALL, currencyId);

        ItemStack[] before = source.snapshot();
        if (source.take(product, amount) != amount) {
            source.restore(before);
            return Result.of(Status.FAILED, currencyId);
        }
        if (!currency.deposit(player, total)) {
            source.restore(before);
            return Result.of(Status.FAILED, currencyId);
        }
        plugin.getStats().record(player.getUniqueId(), player.getName(), key(category, product), currencyId, amount, total);
        plugin.getMarket().record(key(category, product), amount);
        plugin.getLimits().record(productKey, amount);
        if (budgeted) plugin.getLimits().spend(seller, total);
        runCommands(player, category, product, amount, total, currency);
        plugin.getQuests().onSold(player, category.id(), productKey, amount, total);
        return new Result(Status.SOLD, amount, total, currencyId);
    }

    /** True while the player's buyer level is below what the category asks for. */
    public boolean isLocked(Player player, SellerCategory category) {
        return category.minLevel() > plugin.getProgression().levelNumber(player.getUniqueId());
    }

    public Batch sellAll(Player player, List<SellerCategory> categories) {
        return sellAll(player, categories, ItemSource.ofPlayer(player));
    }

    /** Sells every product of the given categories that the source holds and the player may sell right now. */
    public Batch sellAll(Player player, List<SellerCategory> categories, ItemSource source) {
        return sellAll(player, categories, source, null);
    }

    public Batch sellAll(Player player, List<SellerCategory> categories, ItemSource source, Seller seller) {
        int items = 0;
        Map<String, Double> totals = new LinkedHashMap<>();
        List<Line> lines = new ArrayList<>();
        Status failure = null;
        for (SellerCategory category : categories) {
            if (!category.visibleTo(player) || isLocked(player, category)) continue;
            for (SellerProduct product : category.products()) {
                if (!product.enabled() || source.count(product) <= 0) continue;
                Result result = sell(player, category, product, -1, source, seller);
                if (result.sold()) {
                    items += result.amount();
                    totals.merge(result.currency(), result.total(), Double::sum);
                    lines.add(new Line(plugin.itemName(product.item()), result.amount(), result.total(), result.currency()));
                } else if (failure == null) {
                    failure = result.status();
                }
            }
        }
        return new Batch(items, totals, failure, lines);
    }

    /** What selling everything of a product would pay right now, for the lore. */
    public double estimate(Player player, SellerCategory category, SellerProduct product) {
        return estimate(player, category, product, ItemSource.ofPlayer(player));
    }

    public double estimate(Player player, SellerCategory category, SellerProduct product, ItemSource source) {
        int have = Math.min(source.count(product), remainingToday(player, category, product));
        if (have <= 0) return 0.0;
        return payout(player, category, product, have, plugin.getEconomies().find(product.currency()));
    }

    /** Estimated payout of everything a source holds, per currency, without selling anything. */
    public Map<String, Double> estimateAll(Player player, List<SellerCategory> categories, ItemSource source) {
        Map<String, Double> totals = new LinkedHashMap<>();
        for (SellerCategory category : categories) {
            if (!category.visibleTo(player) || isLocked(player, category)) continue;
            for (SellerProduct product : category.products()) {
                if (!product.enabled()) continue;
                double value = estimate(player, category, product, source);
                if (value > 0.0) totals.merge(product.currency(), value, Double::sum);
            }
        }
        return totals;
    }

    private void runCommands(Player player, SellerCategory category, SellerProduct product, int amount, double total,
                             EconomyService.Currency currency) {
        for (String command : product.commands()) {
            String line = command.startsWith("/") ? command.substring(1) : command;
            line = line.replace("{player}", player.getName())
                    .replace("{amount}", String.valueOf(amount))
                    .replace("{total}", String.valueOf(total))
                    .replace("{currency}", currency.id())
                    .replace("{product}", product.id())
                    .replace("{category}", category.id());
            if (line.isBlank()) continue;
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line);
            } catch (RuntimeException failure) {
                Log.error("Команда товара " + key(category, product) + " не выполнена", failure);
            }
        }
    }
}
