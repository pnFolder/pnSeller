package ru.privatenull.pnseller.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.quest.Quests;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The player's quests: first the lines (paths) as cards, then the tasks of one line with their progress, rewards and
 * what is still locked. With a single line the first screen is skipped.
 */
public final class QuestsMenu {

    private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
    private static final String SINGLE = "single";

    private final PnSellerPlugin plugin;

    public QuestsMenu(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    /** Opens the quests; {@code backTo} is the seller to return to, or {@code null} for no back button. */
    public void open(Player player, String backTo) {
        List<Quests.Line> lines = plugin.getQuests().visibleTo(player);
        SellerHolder holder = new SellerHolder(SellerHolder.Kind.HUB);
        holder.sellerId = backTo;
        if (lines.size() == 1) {
            holder.categoryId = lines.get(0).id();
            holder.productId = SINGLE;
        }
        show(holder, player);
    }

    /** Opens one line straight away, for a command that belongs to it. */
    public void openLine(Player player, String lineId) {
        SellerHolder holder = new SellerHolder(SellerHolder.Kind.HUB);
        holder.categoryId = lineId;
        holder.productId = SINGLE;
        show(holder, player);
    }

    private void show(SellerHolder holder, Player player) {
        boolean overview = holder.categoryId == null;
        String title = overview ? "&0Задания" : "&0Задания · " + plain(lineName(holder.categoryId));
        Inventory inventory = Bukkit.createInventory(holder, 54, ColorUtil.colorize(title));
        holder.bind(inventory);
        render(holder, player);
        plugin.openGui(player, inventory);
    }

    private String lineName(String id) {
        Quests.Line line = plugin.getQuests().line(id);
        return line == null ? id : line.name();
    }

    private void render(SellerHolder holder, Player player) {
        holder.clear();
        ItemStack filler = Icons.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < 54; slot++) holder.set(slot, filler);
        if (holder.categoryId == null) renderLines(holder, player);
        else renderLine(holder, player);
        boolean toLines = holder.categoryId != null && !SINGLE.equals(holder.productId);
        if (toLines || holder.sellerId != null) {
            holder.set(45, Icons.head(SellerDesign.ARROW_LEFT, Icons.ACCENT + "Назад", "", Icons.click("ЛКМ", "Вернуться")),
                    (who, click) -> {
                        plugin.playSound(who, "click");
                        if (toLines) {
                            holder.categoryId = null;
                            holder.page = 0;
                            show(holder, who);
                        } else {
                            plugin.getMenus().openSeller(who, holder.sellerId, null);
                        }
                    });
        }
        holder.set(53, Icons.head(SellerDesign.CROSS, Icons.BAD + "Закрыть"), (who, click) -> who.closeInventory());
    }

    // ------------------------------------------------------------------ lines

    private void renderLines(SellerHolder holder, Player player) {
        holder.set(4, Icons.head(SellerDesign.TROPHY, "&#F6E58DЗадания", "",
                " " + Icons.DIM + "Выбирайте линию, продавайте товары",
                " " + Icons.DIM + "и получайте награды за выполнение."));
        List<Quests.Line> lines = plugin.getQuests().visibleTo(player);
        if (lines.isEmpty()) {
            holder.set(22, Icons.item(Material.BARRIER, "&#FFB347Заданий пока нет", "",
                    " " + Icons.DIM + "Администратор ещё не добавил задания."));
            return;
        }
        for (int i = 0; i < lines.size() && i < SLOTS.length; i++) {
            Quests.Line line = lines.get(i);
            holder.set(SLOTS[i], lineCard(player.getUniqueId(), line), (who, click) -> {
                String locked = plugin.getQuests().lineLock(who.getUniqueId(), line);
                if (locked != null) {
                    plugin.playSound(who, "error");
                    return;
                }
                plugin.playSound(who, "click");
                holder.categoryId = line.id();
                holder.page = 0;
                show(holder, who);
            });
        }
    }

    private ItemStack lineCard(UUID id, Quests.Line line) {
        Quests quests = plugin.getQuests();
        String locked = quests.lineLock(id, line);
        int[] counts = quests.counts(id, line);
        boolean complete = quests.complete(id, line);
        List<String> lore = new ArrayList<>();
        lore.add("");
        for (String text : line.description()) lore.add(" " + Icons.DIM + text);
        if (!line.description().isEmpty()) lore.add("");
        lore.add(" " + Icons.TEXT + "Выполнено: " + Icons.VALUE + counts[0] + Icons.DIM + "/" + counts[1] + " " + bar(counts[0], counts[1]));
        lore.add(" " + Icons.TEXT + "Порядок: " + Icons.VALUE + (line.mode() == Quests.Mode.SEQUENTIAL ? "по очереди" : "любые сразу"));
        lore.add("");
        if (locked != null) {
            lore.add(" " + Icons.BAD + "✘ " + locked);
        } else if (complete) {
            lore.add(" &#7DDC8FЛиния пройдена");
        } else {
            lore.add(Icons.click("ЛКМ", "Открыть задания"));
        }
        if (locked != null) return Icons.head(SellerDesign.LOCK, "&#69747E" + plain(line.name()), lore);
        ItemStack item = Icons.item(line.icon(), (complete ? "&#7DDC8F" : "&#F6E58D") + line.name(), lore);
        return complete ? Icons.glow(item) : item;
    }

    // ------------------------------------------------------------------ tasks of one line

    private void renderLine(SellerHolder holder, Player player) {
        Quests quests = plugin.getQuests();
        Quests.Line line = quests.line(holder.categoryId);
        if (line == null) {
            holder.categoryId = null;
            renderLines(holder, player);
            return;
        }
        UUID id = player.getUniqueId();
        int[] counts = quests.counts(id, line);
        holder.set(4, Icons.item(line.icon(), "&#F6E58D" + line.name(), List.of("",
                " " + Icons.TEXT + "Выполнено: " + Icons.VALUE + counts[0] + Icons.DIM + "/" + counts[1] + " " + bar(counts[0], counts[1]),
                " " + Icons.DIM + (line.mode() == Quests.Mode.SEQUENTIAL ? "Задания открываются по очереди" : "Все задания открыты сразу"))));
        List<Quests.Quest> list = line.quests();
        int pages = Math.max(1, (list.size() + SLOTS.length - 1) / SLOTS.length);
        holder.page = Math.min(Math.max(0, holder.page), pages - 1);
        int first = holder.page * SLOTS.length;
        for (int i = first; i < Math.min(list.size(), first + SLOTS.length); i++) {
            holder.set(SLOTS[i - first], questCard(id, list.get(i)));
        }
        if (holder.page > 0) holder.set(48, pager(false, holder.page, pages), (who, click) -> {
            holder.page--;
            plugin.playSound(who, "click");
            render(holder, who);
        });
        if (holder.page < pages - 1) holder.set(50, pager(true, holder.page + 2, pages), (who, click) -> {
            holder.page++;
            plugin.playSound(who, "click");
            render(holder, who);
        });
    }

    private ItemStack pager(boolean forward, int target, int pages) {
        ItemStack item = Icons.head(forward ? SellerDesign.ARROW_RIGHT : SellerDesign.ARROW_LEFT,
                Icons.ACCENT + (forward ? "Вперёд" : "Назад"), "",
                " " + Icons.TEXT + "Страница " + Icons.VALUE + target + Icons.DIM + "/" + pages);
        item.setAmount(Math.max(1, Math.min(64, target)));
        return item;
    }

    private ItemStack questCard(UUID id, Quests.Quest quest) {
        Quests quests = plugin.getQuests();
        Quests.Status status = quests.status(id, quest);
        String reason = quests.lockReason(id, quest);
        List<String> lore = new ArrayList<>();
        lore.add("");
        if (quest.extra()) lore.add(" &#FFD166★ Особое задание");
        for (String text : quest.description()) lore.add(" " + Icons.DIM + text);
        if (quest.extra() || !quest.description().isEmpty()) lore.add("");
        for (Quests.Goal goal : quest.goals()) {
            double have = quests.progress(id, quest, goal);
            boolean met = have + 1e-9 >= goal.amount();
            lore.add(" " + (met ? "&#7DDC8F✔ " : "&#F6E58D▪ ") + "&f" + quests.describe(goal));
            lore.add("   " + Icons.DIM + quests.amount(goal, have) + "/" + quests.amount(goal, goal.amount()) + " "
                    + bar(have, goal.amount()));
        }
        lore.add("");
        lore.addAll(rewardLines(quest));
        lore.add("");
        switch (status) {
            case DONE -> lore.add(" &#7DDC8FВыполнено, награда получена");
            case LOCKED -> lore.add(" " + Icons.BAD + "✘ " + reason);
            case ACTIVE -> lore.add(" " + Icons.WARN + (quest.repeat() == Quests.Repeat.DAILY
                    ? "Сегодня в процессе, обновится в полночь" : "В процессе: продавайте нужное"));
        }
        if (!quests.valid(quest)) lore.add(" " + Icons.BAD + "⚠ Задание настроено с ошибкой, сообщите администратору");

        if (status == Quests.Status.LOCKED) {
            return Icons.head(SellerDesign.LOCK, "&#69747E" + plain(quest.name()), lore);
        }
        String prefix = status == Quests.Status.DONE ? "&#7DDC8F✔ " : "&#F6E58D";
        ItemStack item = Icons.item(quest.icon(), prefix + quest.name(), lore);
        return status == Quests.Status.DONE ? Icons.glow(item) : item;
    }

    private List<String> rewardLines(Quests.Quest quest) {
        Quests.Reward reward = quest.reward();
        List<String> lines = new ArrayList<>();
        lines.add(" " + Icons.TEXT + "Награда:");
        if (reward.empty()) {
            lines.add("   " + Icons.DIM + "без награды");
            return lines;
        }
        if (reward.money() > 0.0) lines.add("   " + Icons.VALUE + plugin.formatMoney(reward.currency(), reward.money()));
        if (reward.bonus() > 1.0) lines.add("   " + Icons.VALUE + "бонус ×" + trim(reward.bonus()) + " к выручке за задание");
        for (ItemStack item : reward.items()) lines.add("   " + Icons.VALUE + plugin.itemName(item) + " ×" + item.getAmount());
        if (!reward.commands().isEmpty()) lines.add("   " + Icons.VALUE + "особая награда");
        return lines;
    }

    // ------------------------------------------------------------------ small things

    private static String bar(double have, double total) {
        int filled = total <= 0.0 ? 0 : (int) Math.round(Math.min(1.0, have / total) * 10.0);
        return "&#7DDC8F" + "▮".repeat(filled) + "&#3A4047" + "▮".repeat(10 - filled);
    }

    private static String trim(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    private static String plain(String text) {
        return ColorUtil.colorize(text == null ? "" : text).replaceAll("§.", "");
    }
}
