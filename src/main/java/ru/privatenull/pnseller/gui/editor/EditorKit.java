package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Helpers shared by the editor screens: creating menus, chat prompts, small buttons and the confirmation dialog. */
final class EditorKit {

    final PnSellerPlugin plugin;

    EditorKit(PnSellerPlugin plugin) {
        this.plugin = plugin;
    }

    SellerHolder create(int size, String title) {
        SellerHolder holder = new SellerHolder(SellerHolder.Kind.EDITOR);
        Inventory inventory = Bukkit.createInventory(holder, size, ColorUtil.component(title));
        holder.bind(inventory);
        return holder;
    }

    void say(Player player, String text) {
        player.sendMessage(plugin.getMessages().text("editor-line", "text", text));
    }

    void click(Player player) {
        plugin.playSound(player, "click");
    }

    void ok(Player player) {
        plugin.playSound(player, "sell");
    }

    void fail(Player player, String text) {
        say(player, text);
        plugin.playSound(player, "error");
    }

    void ask(Player player, String question, Consumer<String> onInput, Runnable onCancel) {
        plugin.getMenus().ask(player, question, onInput, onCancel);
    }

    ItemStack back(String label) {
        return Icons.head(SellerDesign.ARROW_LEFT, Icons.ACCENT + label, "", Icons.click("ЛКМ", "Вернуться"));
    }

    ItemStack filler() {
        return Icons.filler(Material.BLACK_STAINED_GLASS_PANE);
    }

    static String onOff(boolean value) {
        return value ? "&aвключено" : "&cвыключено";
    }

    static List<String> join(List<String> head, String... tail) {
        List<String> lines = new ArrayList<>(head);
        lines.addAll(List.of(tail));
        return lines;
    }

    static String number(double value) {
        String text = String.format(Locale.US, "%.2f", value);
        return text.replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ------------------------------------------------------------------ studio tiles

    /** Lore of a studio button: grey description, then "parameter ↳ value" pairs, then coloured click hints. */
    static List<String> lore(String[] about, String[][] params, String... hints) {
        List<String> lore = new ArrayList<>();
        lore.add("");
        for (String line : about) lore.add(" " + Icons.DIM + line);
        if (about.length > 0) lore.add("");
        for (String[] pair : params) {
            lore.addAll(Icons.row(pair[0], pair[1]));
        }
        if (params.length > 0) lore.add("");
        for (String hint : hints) lore.add(hint);
        return lore;
    }

    /** Green adds or switches on, red removes, yellow asks for typing, blue opens a section: one glance tells which. */
    static String colorFor(String name, String... hints) {
        String all = (name + " " + String.join(" ", hints)).toLowerCase(Locale.ROOT);
        if (all.contains("удалить") || all.contains("очистить") || all.contains("сбросить") || all.contains("открепить")) return Icons.BAD;
        if (all.contains("создать") || all.contains("добавить") || all.contains("переключить") || all.contains("выбрать эту")) return "&#7DDC8F";
        if (all.contains("изменить") || all.contains("ввести")) return "&#F6E58D";
        return Icons.ACCENT;
    }

    ItemStack tile(String texture, String name, String[] about, String[][] params, String... hints) {
        return Icons.head(texture, colorFor(name, hints) + name, lore(about, params, hints).toArray(String[]::new));
    }

    ItemStack tile(Material material, String name, String[] about, String[][] params, String... hints) {
        return Icons.item(material, colorFor(name, hints) + name, lore(about, params, hints));
    }

    ItemStack tile(ItemStack base, String name, String[] about, String[][] params, String... hints) {
        return Icons.decorate(base, colorFor(name, hints) + name, lore(about, params, hints));
    }

    /** A glass pane that names the group of buttons to its right. */
    ItemStack section(String title, String note) {
        return Icons.item(Material.CYAN_STAINED_GLASS_PANE, "&#5FD7FF&l" + title, "", " " + Icons.DIM + note);
    }

    static String[] text(String... lines) {
        return lines;
    }

    static String[][] params(String... flat) {
        String[][] result = new String[flat.length / 2][];
        for (int i = 0; i < result.length; i++) result[i] = new String[]{flat[i * 2], flat[i * 2 + 1]};
        return result;
    }

    /**
     * The bottom row every studio screen shares: back on the left, what this screen is in the middle, close on the right.
     * Slots 45 and 53 are taken; the caller may still use 46-52.
     */
    void navigation(SellerHolder holder, String backLabel, Consumer<Player> back, String title, String... about) {
        if (back != null) holder.set(45, back(backLabel), (who, click) -> {
            click(who);
            back.accept(who);
        });
        holder.set(53, Icons.head(SellerDesign.CROSS, Icons.BAD + "Закрыть", "", Icons.click("ЛКМ", "Закрыть меню")),
                (who, click) -> who.closeInventory());
    }

    /** Opens a yes/no dialog; both answers run their callback, which should open the next screen. */
    void confirm(Player player, String question, List<String> details, Runnable yes, Runnable no) {
        SellerHolder holder = create(27, "&0Подтверждение");
        holder.set(13, Icons.item(Material.PAPER, Icons.WARN + question, details));
        holder.set(11, Icons.item(Material.LIME_CONCRETE, "&aПодтвердить", "", Icons.click("ЛКМ", "Да, сделать")), (who, type) -> yes.run());
        holder.set(15, Icons.item(Material.RED_CONCRETE, "&cОтмена", "", Icons.click("ЛКМ", "Нет, оставить")), (who, type) -> no.run());
        holder.fillEmpty(filler(), 0, 26);
        plugin.openGui(player, holder.getInventory());
    }

    /** A pager arrow; the stack amount shows the page it leads to. */
    ItemStack page(boolean forward, int target, int pages) {
        ItemStack item = Icons.head(forward ? SellerDesign.ARROW_RIGHT : SellerDesign.ARROW_LEFT,
                Icons.ACCENT + (forward ? "Вперёд" : "Назад"), "",
                " " + Icons.TEXT + "Страница " + Icons.VALUE + target + Icons.DIM + "/" + pages);
        item.setAmount(Math.max(1, Math.min(64, target)));
        return item;
    }
}
