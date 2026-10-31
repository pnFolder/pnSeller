package ru.privatenull.pnseller.gui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.config.Texts;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.progress.Level;
import ru.privatenull.pnseller.progress.Progression;
import ru.privatenull.pnseller.seller.Layout;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.shop.SellService;
import ru.privatenull.pnseller.support.text.ColorUtil;
import ru.privatenull.pnseller.support.text.TimeText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pieces shared by every seller menu: buttons that exist on all of them, decor, and the sale messages. */
public final class MenuKit {

    private final PnSellerPlugin plugin;

    public MenuKit(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    /** Categories a seller buys for this player: its own list (or all) narrowed to what the player may see. */
    public List<SellerCategory> categoriesOf(Seller seller, Player player) {
        List<SellerCategory> visible = plugin.getRegistry().visibleTo(player);
        if (seller.categories().isEmpty()) return visible;
        List<SellerCategory> result = new ArrayList<>();
        for (SellerCategory category : visible) if (seller.categories().contains(category.id())) result.add(category);
        return result;
    }

    // ------------------------------------------------------------------ common buttons

    /** Draws the buttons every seller type may have: info, close, back, editor, auto-sell and custom decor. */
    public void commonButtons(SellerHolder holder, Seller seller, Player player, Runnable refresh) {
        Layout layout = seller.layout();
        Texts gui = plugin.getGui();
        for (int slot : layout.slots(Layout.INFO)) {
            holder.set(slot, Icons.head(SellerDesign.INFO, gui.raw("shop.info.name"),
                    withBudget(infoLore(player), seller).toArray(String[]::new)));
        }
        for (int slot : layout.slots(Layout.CLOSE)) {
            holder.set(slot, Icons.head(SellerDesign.BACK, gui.raw("shop.close.name"),
                    gui.lines("shop.close.lore").toArray(String[]::new)), (who, click) -> who.closeInventory());
        }
        for (int slot : layout.slots(Layout.BACK)) {
            holder.set(slot, Icons.head(SellerDesign.MENU, gui.raw("shop.back.name"),
                    gui.lines("shop.back.lore").toArray(String[]::new)), (who, click) -> {
                plugin.playSound(who, "click");
                plugin.getMenus().openHub(who);
            });
        }
        if (player.hasPermission("pnseller.admin")) {
            for (int slot : layout.slots(Layout.EDITOR)) {
                holder.set(slot, Icons.head(SellerDesign.LAYOUT, gui.raw("shop.editor.name"),
                        gui.lines("shop.editor.lore").toArray(String[]::new)), (who, click) -> {
                    plugin.playSound(who, "click");
                    plugin.getMenus().openStudio(who);
                });
            }
        }
        for (int slot : layout.slots(Layout.ORDERS)) {
            holder.set(slot, Icons.head(SellerDesign.TROPHY, gui.raw("shop.orders.name"),
                    gui.lines("shop.orders.lore").toArray(String[]::new)), (who, click) -> {
                plugin.playSound(who, "click");
                plugin.getMenus().openOrders(who, seller.id());
            });
        }
        boolean auto = plugin.getStats().autoSell(player.getUniqueId());
        for (int slot : layout.slots(Layout.AUTO)) {
            holder.set(slot, Icons.head(SellerDesign.TOGGLE, gui.raw("shop.auto.name"),
                    gui.lines(auto ? "shop.auto.lore-on" : "shop.auto.lore-off").toArray(String[]::new)), (who, click) -> {
                plugin.toggleAutoSell(who);
                plugin.playSound(who, "click");
                refresh.run();
            });
        }
    }

    /** Draws decor characters and fills unused slots of other roles with the seller's {@code empty-fill}. */
    public void decor(SellerHolder holder, Seller seller) {
        Layout layout = seller.layout();
        for (int slot = 0; slot < layout.size(); slot++) {
            char cell = layout.at(slot);
            Seller.Decor decor = seller.decor(cell);
            if (decor != null) {
                holder.set(slot, decor.item(), (who, click) -> decorClick(who, decor));
            } else if (cell != Layout.EMPTY && cell != Layout.PRODUCT && cell != Layout.DEPOSIT
                    && holder.getInventory().getItem(slot) == null) {
                Seller.Decor fill = seller.decor(seller.emptyFill());
                if (fill != null) holder.set(slot, fill.item());
            }
        }
    }

    private void decorClick(Player player, Seller.Decor decor) {
        for (String raw : decor.commands()) {
            String command = raw.trim();
            boolean console = command.regionMatches(true, 0, "[console]", 0, 9);
            if (console) command = command.substring(9).trim();
            else if (command.regionMatches(true, 0, "[player]", 0, 8)) command = command.substring(8).trim();
            command = command.replace("{player}", player.getName());
            if (command.startsWith("/")) command = command.substring(1);
            if (command.isEmpty()) continue;
            Bukkit.dispatchCommand(console ? Bukkit.getConsoleSender() : player, command);
        }
        if (!decor.openSeller().isEmpty()) plugin.getMenus().openSeller(player, decor.openSeller(), null);
        else if (decor.close()) player.closeInventory();
    }

    // ------------------------------------------------------------------ info

    /** Adds the seller's daily budget (shared by the whole server) to an info tooltip. */
    private List<String> withBudget(List<String> lines, Seller seller) {
        if (seller.budget() <= 0.0) return lines;
        List<String> result = new ArrayList<>(lines);
        double spent = plugin.getLimits().budgetSpent(seller.id());
        double left = plugin.getLimits().budgetLeft(seller);
        result.add("");
        result.add(" &#C2CBD3Бюджет скупщика на сегодня:");
        result.add(" &#69747E↳ &#A7F3D0" + plugin.formatMoney(seller.budgetCurrency(), left) + " &#69747Eиз " + plugin.formatMoney(seller.budgetCurrency(), seller.budget()));
        result.add(left <= 0.0 ? " &#FF8A8AСегодня скупщик больше не платит, ждите полночи"
                : " &#69747EОбщий на весь сервер, потрачено " + plugin.formatMoney(seller.budgetCurrency(), spent));
        return result;
    }

    public List<String> infoLore(Player player) {
        Texts gui = plugin.getGui();
        Progression progression = plugin.getProgression();
        Level level = progression.level(player.getUniqueId());
        Level next = progression.nextLevel(player.getUniqueId());
        long sold = plugin.getStats().soldItems(player.getUniqueId());
        String progress = next == null ? gui.raw("shop.info.max-level")
                : bar(next.sold() == level.sold() ? 1.0 : (double) (sold - level.sold()) / (next.sold() - level.sold()))
                + " &#A7F3D0" + sold + "&#69747E/" + next.sold();
        long personal = progression.personalBoosterLeftMillis(player.getUniqueId());
        long global = progression.globalBoosterLeftMillis();
        String boosters = boosterText(progression.personalBooster(player.getUniqueId()), personal,
                progression.globalBooster(), global);
        List<String> lines = new ArrayList<>(gui.lines("shop.info.lore",
                "sold", String.valueOf(sold),
                "earned", earnedText(player),
                "multiplier", multiplierText(progression.multiplier(player)),
                "level", level.name(),
                "level_multiplier", multiplierText(level.multiplier()),
                "level_progress", progress,
                "boosters", boosters,
                "auto", gui.raw(plugin.getStats().autoSell(player.getUniqueId()) ? "shop.auto.on-word" : "shop.auto.off-word")));
        return lines;
    }

    private String boosterText(double personal, long personalLeft, double global, long globalLeft) {
        Texts gui = plugin.getGui();
        List<String> parts = new ArrayList<>();
        if (personal > 1.0) parts.add("x" + multiplierText(personal) + " " + TimeText.format(personalLeft));
        if (global > 1.0) parts.add(gui.raw("shop.info.global-word") + " x" + multiplierText(global) + " "
                + TimeText.format(globalLeft));
        return parts.isEmpty() ? gui.raw("shop.info.no-booster") : String.join("&7, &#A7F3D0", parts);
    }

    public String earnedText(Player player) {
        StringBuilder text = new StringBuilder();
        for (var currency : plugin.getEconomies().currencies()) {
            double earned = plugin.getStats().earned(player.getUniqueId(), currency.id());
            if (earned <= 0.0) continue;
            if (text.length() > 0) text.append("&7, ");
            text.append(plugin.formatMoney(currency.id(), earned));
        }
        return text.length() == 0 ? "0" : text.toString();
    }

    /** Ten-square progress bar, green for the part that is done. */
    public static String bar(double fraction) {
        int filled = (int) Math.round(10.0 * Math.max(0.0, Math.min(1.0, fraction)));
        return "&#A7F3D0" + "■".repeat(filled) + "&#69747E" + "■".repeat(10 - filled);
    }

    public static String multiplierText(double value) {
        String text = String.format(Locale.US, "%.2f", value);
        return text.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ------------------------------------------------------------------ messages

    public void announce(Player player, SellService.Batch batch) {
        Texts messages = plugin.getMessages();
        if (!batch.sold()) {
            player.sendMessage(batch.firstFailure() == null ? messages.text("nothing-to-sell")
                    : failureMessage(batch.firstFailure(), ""));
            plugin.playSound(player, "error");
            return;
        }
        String totals = totalsText(batch);
        player.sendMessage(messages.text("sold-many", "items", String.valueOf(batch.items()), "total", totals));
        if (plugin.getConfig().getBoolean("messages.sold-details", true)) {
            int shown = 0;
            int limit = Math.max(1, plugin.getConfig().getInt("messages.sold-details-max", 8));
            for (SellService.Line line : batch.lines()) {
                if (shown++ >= limit) {
                    player.sendMessage(messages.text("sold-more", "count", String.valueOf(batch.lines().size() - limit)));
                    break;
                }
                player.sendMessage(messages.text("sold-line", "item", line.item(), "amount", String.valueOf(line.amount()),
                        "total", plugin.formatMoney(line.currency(), line.total())));
            }
        }
        actionBar(player, messages.text("sold-actionbar", "total", totals));
        plugin.playSound(player, "sell");
    }

    public String totalsText(SellService.Batch batch) {
        StringBuilder totals = new StringBuilder();
        batch.totals().forEach((currency, total) -> {
            if (totals.length() > 0) totals.append("&7, ");
            totals.append(plugin.formatMoney(currency, total));
        });
        return totals.toString();
    }

    public void announce(Player player, SellerCategory unused, SellService.Result result, ItemStack item) {
        Texts messages = plugin.getMessages();
        if (result.sold()) {
            String total = plugin.formatMoney(result.currency(), result.total());
            player.sendMessage(messages.text("sold", "amount", String.valueOf(result.amount()),
                    "item", plugin.itemName(item), "total", total));
            actionBar(player, messages.text("sold-actionbar", "total", total));
            plugin.playSound(player, "sell");
            return;
        }
        player.sendMessage(failureMessage(result.status(), result.currency()));
        plugin.playSound(player, "error");
    }

    private void actionBar(Player player, String text) {
        if (!plugin.getConfig().getBoolean("messages.sold-actionbar", true)) return;
        try {
            player.spigot().sendMessage(net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
                    net.md_5.bungee.api.chat.TextComponent.fromLegacyText(ColorUtil.colorize(text)));
        } catch (RuntimeException | LinkageError ignored) {
            // Older servers have no action bar API; the chat message already told the player.
        }
    }

    public String failureMessage(SellService.Status status, String currency) {
        Texts messages = plugin.getMessages();
        return switch (status) {
            case NOTHING -> messages.text("nothing-to-sell");
            case DISABLED -> messages.text("product-disabled");
            case NO_PERMISSION -> messages.text("category-no-permission");
            case CURRENCY_UNAVAILABLE -> messages.text("currency-unavailable", "currency", currency);
            case LIMIT_REACHED -> messages.text("limit-reached");
            case SERVER_LIMIT -> messages.text("server-limit-reached");
            case BUDGET_EMPTY -> messages.text("budget-empty");
            case TOO_SMALL -> messages.text("payout-too-small");
            case CANCELLED -> messages.text("sale-cancelled");
            default -> messages.text("sale-failed");
        };
    }
}
