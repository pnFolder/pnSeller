package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.seller.Seller;
import ru.privatenull.pnseller.support.item.ItemFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Settings of one custom button of a menu: its item, name, commands and what a click does. */
final class DecorEditor {

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;

    DecorEditor(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
    }

    void open(Player player, String sellerId, char key) {
        Seller seller = plugin.getSellers().get(sellerId);
        if (seller == null || seller.decor(key) == null) {
            studio.home().open(player, 0);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Кнопка '" + key + "' · " + sellerId);
        holder.sellerId = sellerId;
        render(holder, player, key);
        plugin.openGui(player, holder.getInventory());
    }

    private void render(SellerHolder holder, Player player, char key) {
        Seller seller = plugin.getSellers().get(holder.sellerId);
        Seller.Decor decor = seller == null ? null : seller.decor(key);
        if (decor == null) {
            studio.home().open(player, 0);
            return;
        }
        String id = seller.id();
        String path = "items." + key;
        holder.clear();
        holder.set(4, Icons.withExtraLore(decor.item(), Icons.colorize(List.of("", Icons.ACCENT + "Символ '" + key + "' в схеме"))));

        holder.set(10, kit.tile(decor.item(), "Предмет", EditorKit.text("Кликните по предмету в своём инвентаре,", "чтобы заменить"),
                new String[0][], Icons.click("Предмет", "Заменить")));
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            plugin.getSellers().edit(id, yaml -> yaml.set(path + ".material", item.getType().name()));
            kit.click(who);
            render(holder, who, key);
        });

        holder.set(12, kit.tile(SellerDesign.NAME_TAG, "Название", EditorKit.text("Пробел - без названия"),
                EditorKit.params("Сейчас", nameOf(decor)), Icons.click("ЛКМ", "Изменить")), (who, click) -> {
            kit.click(who);
            kit.ask(who, "Введите название кнопки (пробел - без названия)", text -> {
                plugin.getSellers().edit(id, yaml -> yaml.set(path + ".name", text));
                open(who, id, key);
            }, () -> open(who, id, key));
        });

        List<String> commands = new ArrayList<>(decor.commands());
        holder.set(14, kit.tile(SellerDesign.REWARD_COMMAND, "Команды при клике",
                EditorKit.text("[player] команда - от игрока,", "[console] команда - от консоли, {player} - ник"),
                EditorKit.params("Сейчас", commands.isEmpty() ? "нет" : commands.size() + " шт."),
                Icons.click("ЛКМ", "Добавить"), Icons.click("ПКМ", "Убрать последнюю")), (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                List<String> next = new ArrayList<>(commands);
                if (!next.isEmpty()) next.remove(next.size() - 1);
                plugin.getSellers().edit(id, yaml -> yaml.set(path + ".commands", next));
                render(holder, who, key);
            } else if (click == ClickType.LEFT) {
                kit.ask(who, "Введите команду, например [player] spawn или [console] give {player} apple", text -> {
                    List<String> next = new ArrayList<>(commands);
                    next.add(text);
                    plugin.getSellers().edit(id, yaml -> yaml.set(path + ".commands", next));
                    open(who, id, key);
                }, () -> open(who, id, key));
            }
        });

        holder.set(16, kit.tile(SellerDesign.GEAR, "Закрывать меню", EditorKit.text("Закрыть окно после клика"),
                EditorKit.params("Сейчас", EditorKit.onOff(decor.close())), Icons.click("ЛКМ", "Переключить")), (who, click) -> {
            plugin.getSellers().edit(id, yaml -> yaml.set(path + ".close", !decor.close()));
            kit.click(who);
            render(holder, who, key);
        });

        holder.set(28, kit.tile(SellerDesign.FRAME, "Открывать скупщика", EditorKit.text("Кнопка ведёт в другого скупщика"),
                EditorKit.params("Сейчас", decor.openSeller().isEmpty() ? "никого" : decor.openSeller()),
                Icons.click("ЛКМ", "Указать ID"), Icons.click("ПКМ", "Убрать")), (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                plugin.getSellers().edit(id, yaml -> yaml.set(path + ".open-seller", ""));
                render(holder, who, key);
                return;
            }
            kit.ask(who, "Введите ID скупщика, которого открывает кнопка", text -> {
                if (plugin.getSellers().get(text.trim()) == null) kit.fail(who, "&cТакого скупщика нет.");
                else plugin.getSellers().edit(id, yaml -> yaml.set(path + ".open-seller", text.trim().toLowerCase(Locale.ROOT)));
                open(who, id, key);
            }, () -> open(who, id, key));
        });

        holder.set(34, kit.tile(SellerDesign.CROSS, "Удалить кнопку", EditorKit.text("Её слоты в схеме станут пустыми"),
                new String[0][], Icons.click("ЛКМ", "Удалить")), (who, click) -> {
            List<String> rows = new ArrayList<>();
            for (String row : seller.layout().toRows()) rows.add(row.replace(key, ' '));
            plugin.getSellers().edit(id, yaml -> {
                yaml.set(path, null);
                yaml.set("layout.pattern", rows);
            });
            studio.canvas().open(who, id);
        });
        kit.navigation(holder, "К холсту", who -> studio.canvas().open(who, id), "Кнопка '" + key + "'",
                "Настройки своей кнопки меню");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    private static String nameOf(Seller.Decor decor) {
        var meta = decor.item().getItemMeta();
        return meta != null && meta.hasDisplayName() ? meta.getDisplayName() : "без названия";
    }
}
