package ru.privatenull.pnseller.gui.editor;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.gui.Icons;
import ru.privatenull.pnseller.gui.SellerDesign;
import ru.privatenull.pnseller.gui.SellerHolder;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.quest.Quests;
import ru.privatenull.pnseller.support.item.ItemFactory;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Builds quests in the studio: the lines, the tasks of a line, what a task asks for and what it pays. Every click is
 * written to quests.yml at once and the player-facing menu sees it on the next open.
 */
final class QuestEditor {

    private static final int GRID_LIMIT = StudioHome.GRID.length;

    private final PnSellerPlugin plugin;
    private final EditorKit kit;
    private final Studio studio;

    QuestEditor(PnSellerPlugin plugin, EditorKit kit, Studio studio) {
        this.plugin = plugin;
        this.kit = kit;
        this.studio = studio;
    }

    private Quests quests() {
        return plugin.getQuests();
    }

    private boolean edit(Player who, Consumer<YamlConfiguration> change) {
        boolean saved = quests().edit(change);
        if (saved) kit.click(who);
        else kit.fail(who, "&cНе удалось сохранить quests.yml, подробности в консоли.");
        return saved;
    }

    private static String plain(String text) {
        return ColorUtil.colorize(text == null ? "" : text).replaceAll("§.", "");
    }

    private static String linePath(String line) {
        return "lines." + line;
    }

    private static String questPath(String line, String quest) {
        return "lines." + line + ".quests." + quest;
    }

    private static Double number(String text) {
        try {
            double value = Double.parseDouble(text.replace(',', '.').replace(" ", ""));
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException failure) {
            return null;
        }
    }

    private String money(String currency, double value) {
        return plugin.formatMoney(currency, value);
    }

    // ------------------------------------------------------------------ all lines

    void lines(Player player) {
        SellerHolder holder = kit.create(54, "&0Задания · линии");
        renderLines(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderLines(SellerHolder holder, Player player) {
        holder.clear();
        List<Quests.Line> all = quests().lines();
        holder.set(4, kit.tile(SellerDesign.TROPHY, "Задания",
                EditorKit.text("Линия - путь из заданий. Задание просит", "продать товары и платит награду.",
                        "Игроки видят их по кнопке «Задания»", "в меню скупщика (роль Q на холсте)"),
                EditorKit.params("Линий", String.valueOf(all.size()), "Заданий", String.valueOf(quests().questCount()))));
        for (int i = 0; i < all.size() && i < GRID_LIMIT; i++) {
            Quests.Line line = all.get(i);
            holder.set(StudioHome.GRID[i], lineCard(line), (who, click) -> {
                switch (click) {
                    case LEFT -> {
                        kit.click(who);
                        line(who, line.id());
                    }
                    case SHIFT_LEFT -> {
                        moveLine(who, line.id(), -1);
                        renderLines(holder, who);
                    }
                    case SHIFT_RIGHT -> {
                        moveLine(who, line.id(), 1);
                        renderLines(holder, who);
                    }
                    case DROP, CONTROL_DROP -> {
                        kit.click(who);
                        kit.confirm(who, "Удалить линию " + plain(line.name()) + "?",
                                List.of(" " + Icons.TEXT + "Вместе с " + line.quests().size() + " заданиями",
                                        " " + Icons.DIM + "Прогресс игроков тоже пропадёт"), () -> {
                                    if (edit(who, yaml -> yaml.set(linePath(line.id()), null))) quests().forget(line.id() + "/");
                                    lines(who);
                                }, () -> lines(who));
                    }
                    default -> {
                    }
                }
            });
        }
        holder.set(49, kit.tile(SellerDesign.PLUS, "Новая линия", EditorKit.text("Пустая линия с одним заданием"),
                new String[0][], Icons.click("ЛКМ", "Создать")), (who, click) -> {
            kit.click(who);
            kit.ask(who, "Введите ID новой линии (a-z, 0-9, _ и -)", text -> {
                String id = text.trim().toLowerCase(java.util.Locale.ROOT);
                if (!Quests.validId(id) || quests().line(id) != null) {
                    kit.fail(who, "&cID недопустим или уже занят.");
                } else {
                    createLine(who, id);
                    line(who, id);
                    return;
                }
                lines(who);
            }, () -> lines(who));
        });
        holder.set(51, commandTile("Своя команда заданий", "Ещё одна команда, открывающая окно заданий", quests().commands()),
                (who, click) -> editCommands(who, click, quests().commands(), null, () -> lines(who)));
        holder.set(47, kit.tile(SellerDesign.EYE, "Посмотреть как игрок", EditorKit.text("Откроет окно заданий игрока"),
                new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            plugin.getMenus().openQuests(who, null);
        });
        kit.navigation(holder, "К верстаку", who -> studio.home().open(who, 0), "Задания", "Линии заданий");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    private ItemStack commandTile(String name, String about, List<String> current) {
        return kit.tile(SellerDesign.REWARD_COMMAND, name, EditorKit.text(about, "(без /, одно слово). /quest работает всегда"),
                EditorKit.params("Сейчас", current.isEmpty() ? "нет" : "/" + String.join(", /", current)),
                Icons.click("ЛКМ", "Добавить"), Icons.click("ПКМ", "Убрать последнюю"));
    }

    /** Adds a command to, or takes the last one from, the quest window ({@code lineId == null}) or a line. */
    private void editCommands(Player who, ClickType click, List<String> current, String lineId, Runnable reopen) {
        kit.click(who);
        String path = lineId == null ? "commands" : linePath(lineId) + ".commands";
        List<String> next = new ArrayList<>(current);
        if (click == ClickType.RIGHT) {
            if (!next.isEmpty()) next.remove(next.size() - 1);
            edit(who, yaml -> yaml.set(path, next));
            reopen.run();
        } else if (click == ClickType.LEFT) {
            kit.ask(who, "Введите команду без / (одно слово, например: zadaniya)", text -> {
                String command = text.trim().toLowerCase(java.util.Locale.ROOT).replace("/", "");
                if (command.isEmpty() || command.contains(" ")) {
                    kit.fail(who, "&cКоманда должна быть одним словом.");
                } else if (plugin.getServer().getCommandMap().getCommand(command) != null
                        || plugin.getSellers().byCommand(command) != null
                        || (quests().claims(command) && !current.contains(command))) {
                    kit.fail(who, "&cКоманда /" + command + " уже занята. Придумайте другую.");
                } else {
                    next.add(command);
                    edit(who, yaml -> yaml.set(path, next));
                }
                reopen.run();
            }, reopen);
        }
    }

    private ItemStack lineCard(Quests.Line line) {
        List<String> about = new ArrayList<>();
        about.add(line.mode() == Quests.Mode.SEQUENTIAL ? "По очереди: каждое после предыдущего" : "Все задания открыты сразу");
        if (!line.requires().isEmpty()) about.add("Откроется после: " + String.join(", ", line.requires()));
        if (!line.permission().isBlank()) about.add("Право: " + line.permission());
        return Icons.decorate(new ItemStack(line.icon()), "&#F6E58D" + line.name(), EditorKit.lore(
                about.toArray(String[]::new), EditorKit.params("Заданий", String.valueOf(line.quests().size()), "ID", line.id()),
                Icons.click("ЛКМ", "Открыть"), Icons.click("Shift + ЛКМ / ПКМ", "Сдвинуть влево / вправо"),
                Icons.click("Q", "Удалить")));
    }

    private void createLine(Player who, String id) {
        int order = quests().lines().size();
        edit(who, yaml -> {
            String path = linePath(id);
            yaml.set(path + ".order", order);
            yaml.set(path + ".name", "&#F6E58DНовая линия");
            yaml.set(path + ".icon", "BOOK");
            yaml.set(path + ".mode", "SEQUENTIAL");
            yaml.set(path + ".repeat", "ONCE");
            writeNewQuest(yaml, id, "first", 0);
        });
    }

    private void moveLine(Player who, String id, int delta) {
        List<String> ids = new ArrayList<>();
        for (Quests.Line line : quests().lines()) ids.add(line.id());
        int from = ids.indexOf(id);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= ids.size()) return;
        ids.add(to, ids.remove(from));
        edit(who, yaml -> {
            for (int i = 0; i < ids.size(); i++) yaml.set(linePath(ids.get(i)) + ".order", i);
        });
    }

    // ------------------------------------------------------------------ one line

    void line(Player player, String lineId) {
        if (quests().line(lineId) == null) {
            lines(player);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Линия · " + plain(quests().line(lineId).name()));
        holder.categoryId = lineId;
        renderLine(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderLine(SellerHolder holder, Player player) {
        Quests.Line line = quests().line(holder.categoryId);
        if (line == null) {
            lines(player);
            return;
        }
        String id = line.id();
        holder.clear();
        holder.set(4, Icons.decorate(new ItemStack(line.icon()), "&#F6E58D" + line.name(), EditorKit.lore(
                line.description().toArray(String[]::new), EditorKit.params("Заданий", String.valueOf(line.quests().size()),
                        "Порядок", line.mode() == Quests.Mode.SEQUENTIAL ? "по очереди" : "все сразу"))));

        holder.set(1, kit.tile(SellerDesign.NAME_TAG, "Название линии", EditorKit.text("Цвета & и &#RRGGBB"),
                EditorKit.params("Сейчас", line.name()), Icons.click("ЛКМ", "Изменить")), (who, click) -> {
            kit.click(who);
            kit.ask(who, "Введите название линии", text -> {
                edit(who, yaml -> yaml.set(linePath(id) + ".name", text));
                line(who, id);
            }, () -> line(who, id));
        });
        holder.set(2, kit.tile(new ItemStack(line.icon()), "Иконка", EditorKit.text("Кликните предметом в своём", "инвентаре, чтобы заменить"),
                new String[0][], Icons.click("Предмет", "Заменить")));
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            edit(who, yaml -> yaml.set(linePath(id) + ".icon", item.getType().name()));
            renderLine(holder, who);
        });
        holder.set(3, kit.tile(SellerDesign.GUIDE, "Описание", EditorKit.text("Строки под названием линии"),
                EditorKit.params("Строк", String.valueOf(line.description().size())),
                Icons.click("ЛКМ", "Добавить строку"), Icons.click("ПКМ", "Убрать последнюю")), (who, click) -> {
            kit.click(who);
            List<String> next = new ArrayList<>(line.description());
            if (click == ClickType.RIGHT) {
                if (!next.isEmpty()) next.remove(next.size() - 1);
                edit(who, yaml -> yaml.set(linePath(id) + ".description", next));
                renderLine(holder, who);
            } else if (click == ClickType.LEFT) {
                kit.ask(who, "Введите строку описания", text -> {
                    next.add(text);
                    edit(who, yaml -> yaml.set(linePath(id) + ".description", next));
                    line(who, id);
                }, () -> line(who, id));
            }
        });
        boolean sequential = line.mode() == Quests.Mode.SEQUENTIAL;
        holder.set(5, kit.tile(SellerDesign.ARROW_RIGHT, "Порядок заданий",
                EditorKit.text("По очереди: следующее открывается", "после предыдущего. Все сразу: любое можно брать"),
                EditorKit.params("Сейчас", sequential ? "по очереди" : "все сразу"), Icons.click("ЛКМ", "Переключить")), (who, click) -> {
            edit(who, yaml -> yaml.set(linePath(id) + ".mode", sequential ? "OPEN" : "SEQUENTIAL"));
            renderLine(holder, who);
        });
        holder.set(6, kit.tile(SellerDesign.LOCK, "Откроется после",
                EditorKit.text("Линии, которые надо пройти раньше.", "Так делают большие цепочки: пять линий,", "а потом финальная"),
                EditorKit.params("Сейчас", line.requires().isEmpty() ? "сразу" : String.join(", ", line.requires())),
                Icons.click("ЛКМ", "Выбрать линии")), (who, click) -> {
            kit.click(who);
            requires(who, id);
        });
        holder.set(7, kit.tile(SellerDesign.KEY, "Право на линию", EditorKit.text("Кто видит линию; пусто - все"),
                EditorKit.params("Сейчас", line.permission().isBlank() ? "все" : line.permission()),
                Icons.click("ЛКМ", "Изменить"), Icons.click("ПКМ", "Открыть всем")), (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                edit(who, yaml -> yaml.set(linePath(id) + ".permission", ""));
                renderLine(holder, who);
                return;
            }
            kit.ask(who, "Введите право, например pnseller.vip", text -> {
                edit(who, yaml -> yaml.set(linePath(id) + ".permission", text.trim()));
                line(who, id);
            }, () -> line(who, id));
        });

        holder.set(8, commandTile("Своя команда линии", "Команда, открывающая прямо эту линию", line.commands()),
                (who, click) -> editCommands(who, click, line.commands(), id, () -> line(who, id)));

        List<Quests.Quest> list = line.quests();
        for (int i = 0; i < list.size() && i < GRID_LIMIT; i++) {
            Quests.Quest quest = list.get(i);
            holder.set(StudioHome.GRID[i], questCard(quest, i + 1), (who, click) -> {
                switch (click) {
                    case LEFT -> {
                        kit.click(who);
                        quest(who, id, quest.id());
                    }
                    case SHIFT_LEFT -> {
                        moveQuest(who, id, quest.id(), -1);
                        renderLine(holder, who);
                    }
                    case SHIFT_RIGHT -> {
                        moveQuest(who, id, quest.id(), 1);
                        renderLine(holder, who);
                    }
                    case DROP, CONTROL_DROP -> {
                        kit.click(who);
                        deleteQuest(who, id, quest);
                    }
                    default -> {
                    }
                }
            });
        }
        if (list.size() < GRID_LIMIT) {
            holder.set(49, kit.tile(SellerDesign.PLUS, "Новое задание", EditorKit.text("Добавить задание в конец линии"),
                    new String[0][], Icons.click("ЛКМ", "Создать")), (who, click) -> {
                kit.click(who);
                kit.ask(who, "Введите ID нового задания (a-z, 0-9, _ и -)", text -> {
                    String questId = text.trim().toLowerCase(java.util.Locale.ROOT);
                    if (!Quests.validId(questId) || quests().quest(id, questId) != null) {
                        kit.fail(who, "&cID недопустим или уже занят.");
                        line(who, id);
                        return;
                    }
                    edit(who, yaml -> writeNewQuest(yaml, id, questId, list.size()));
                    quest(who, id, questId);
                }, () -> line(who, id));
            });
        }
        holder.set(47, kit.tile(SellerDesign.EYE, "Посмотреть как игрок", EditorKit.text("Откроет окно заданий игрока"),
                new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            plugin.getMenus().openQuests(who, null);
        });
        kit.navigation(holder, "К линиям", this::lines, "Линия", "Задания линии");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    private static void writeNewQuest(YamlConfiguration yaml, String lineId, String questId, int order) {
        String path = questPath(lineId, questId);
        yaml.set(path + ".order", order);
        yaml.set(path + ".name", "&#F6E58DНовое задание");
        yaml.set(path + ".icon", "PAPER");
        yaml.set(path + ".goals." + Quests.Goal.ANY, 100);
        yaml.set(path + ".reward.money", 100.0);
    }

    private ItemStack questCard(Quests.Quest quest, int number) {
        List<String> about = new ArrayList<>();
        if (quest.extra()) about.add("★ Особое: появится после основных");
        about.add(quest.repeat() == Quests.Repeat.DAILY ? "Каждый день заново" : "Один раз навсегда");
        for (Quests.Goal goal : quest.goals()) about.add("▪ " + plain(quests().describe(goal)) + ": " + quests().amount(goal, goal.amount()));
        Quests.Reward reward = quest.reward();
        String paid = reward.money() > 0.0 ? money(reward.currency(), reward.money()) : "без денег";
        List<String> params = new ArrayList<>(List.of("Награда", paid));
        if (reward.bonus() > 1.0) params.addAll(List.of("Бонус", "×" + EditorKit.number(reward.bonus())));
        if (!reward.items().isEmpty()) params.addAll(List.of("Предметов", String.valueOf(reward.items().size())));
        if (!reward.commands().isEmpty()) params.addAll(List.of("Команд", String.valueOf(reward.commands().size())));
        ItemStack item = Icons.decorate(new ItemStack(quest.icon()), "&#F6E58D" + number + ". " + quest.name(), EditorKit.lore(
                about.toArray(String[]::new), EditorKit.params(params.toArray(String[]::new)),
                Icons.click("ЛКМ", "Настроить"), Icons.click("Shift + ЛКМ / ПКМ", "Сдвинуть раньше / позже"),
                Icons.click("Q", "Удалить")));
        return quest.extra() ? Icons.glow(item) : item;
    }

    private void moveQuest(Player who, String lineId, String questId, int delta) {
        Quests.Line line = quests().line(lineId);
        if (line == null) return;
        List<String> ids = new ArrayList<>();
        for (Quests.Quest quest : line.quests()) ids.add(quest.id());
        int from = ids.indexOf(questId);
        int to = from + delta;
        if (from < 0 || to < 0 || to >= ids.size()) return;
        ids.add(to, ids.remove(from));
        edit(who, yaml -> {
            for (int i = 0; i < ids.size(); i++) yaml.set(questPath(lineId, ids.get(i)) + ".order", i);
        });
    }

    private void deleteQuest(Player who, String lineId, Quests.Quest quest) {
        Quests.Line line = quests().line(lineId);
        if (line != null && line.quests().size() <= 1) {
            kit.fail(who, "&cВ линии должно остаться хотя бы одно задание. Удалите всю линию.");
            line(who, lineId);
            return;
        }
        kit.confirm(who, "Удалить задание " + plain(quest.name()) + "?",
                List.of(" " + Icons.DIM + "Прогресс игроков тоже пропадёт"), () -> {
                    if (edit(who, yaml -> yaml.set(questPath(lineId, quest.id()), null))) quests().forget(quest.key());
                    line(who, lineId);
                }, () -> line(who, lineId));
    }

    // ------------------------------------------------------------------ which lines must be finished first

    private void requires(Player player, String lineId) {
        SellerHolder holder = kit.create(54, "&0Откроется после");
        holder.categoryId = lineId;
        renderRequires(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderRequires(SellerHolder holder, Player player) {
        Quests.Line line = quests().line(holder.categoryId);
        if (line == null) {
            lines(player);
            return;
        }
        String id = line.id();
        holder.clear();
        holder.set(4, kit.tile(SellerDesign.LOCK, "Откроется после",
                EditorKit.text("Отметьте линии, которые игрок должен", "пройти, прежде чем эта откроется"), new String[0][]));
        int index = 0;
        for (Quests.Line other : quests().lines()) {
            if (other.id().equals(id) || index >= GRID_LIMIT) continue;
            boolean required = line.requires().contains(other.id());
            ItemStack card = Icons.decorate(new ItemStack(other.icon()), (required ? "&#7DDC8F✔ " : "&#69747E") + other.name(),
                    EditorKit.lore(new String[]{required ? "Нужно пройти до этой линии" : "Не требуется"}, new String[0][],
                            Icons.click("ЛКМ", "Переключить")));
            holder.set(StudioHome.GRID[index++], required ? Icons.glow(card) : card, (who, click) -> {
                List<String> next = new ArrayList<>(line.requires());
                if (!next.remove(other.id())) next.add(other.id());
                edit(who, yaml -> yaml.set(linePath(id) + ".requires", next));
                renderRequires(holder, who);
            });
        }
        kit.navigation(holder, "К линии", who -> line(who, id), "Откроется после", "Требования линии");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    // ------------------------------------------------------------------ one task

    void quest(Player player, String lineId, String questId) {
        if (quests().quest(lineId, questId) == null) {
            line(player, lineId);
            return;
        }
        SellerHolder holder = kit.create(54, "&0Задание · " + plain(quests().quest(lineId, questId).name()));
        holder.categoryId = lineId;
        holder.productId = questId;
        renderQuest(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderQuest(SellerHolder holder, Player player) {
        Quests.Quest quest = quests().quest(holder.categoryId, holder.productId);
        if (quest == null) {
            lines(player);
            return;
        }
        String lineId = quest.lineId();
        String id = quest.id();
        String path = questPath(lineId, id);
        holder.clear();
        holder.set(4, questCard(quest, 0));

        holder.set(10, kit.tile(SellerDesign.NAME_TAG, "Название", EditorKit.text("Цвета & и &#RRGGBB"),
                EditorKit.params("Сейчас", quest.name()), Icons.click("ЛКМ", "Изменить")), (who, click) -> {
            kit.click(who);
            kit.ask(who, "Введите название задания", text -> {
                edit(who, yaml -> yaml.set(path + ".name", text));
                quest(who, lineId, id);
            }, () -> quest(who, lineId, id));
        });
        holder.set(12, kit.tile(new ItemStack(quest.icon()), "Иконка", EditorKit.text("Кликните предметом в своём", "инвентаре, чтобы заменить"),
                new String[0][], Icons.click("Предмет", "Заменить")));
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            edit(who, yaml -> yaml.set(path + ".icon", item.getType().name()));
            renderQuest(holder, who);
        });
        holder.set(14, kit.tile(SellerDesign.GUIDE, "Описание", EditorKit.text("Строки под названием задания"),
                EditorKit.params("Строк", String.valueOf(quest.description().size())),
                Icons.click("ЛКМ", "Добавить строку"), Icons.click("ПКМ", "Убрать последнюю")), (who, click) -> {
            kit.click(who);
            List<String> next = new ArrayList<>(quest.description());
            if (click == ClickType.RIGHT) {
                if (!next.isEmpty()) next.remove(next.size() - 1);
                edit(who, yaml -> yaml.set(path + ".description", next));
                renderQuest(holder, who);
            } else if (click == ClickType.LEFT) {
                kit.ask(who, "Введите строку описания", text -> {
                    next.add(text);
                    edit(who, yaml -> yaml.set(path + ".description", next));
                    quest(who, lineId, id);
                }, () -> quest(who, lineId, id));
            }
        });
        boolean daily = quest.repeat() == Quests.Repeat.DAILY;
        holder.set(16, kit.tile(SellerDesign.HOURGLASS, "Как часто",
                EditorKit.text("Один раз навсегда или заново каждый день", "(счётчики обнуляются в полночь)"),
                EditorKit.params("Сейчас", daily ? "каждый день" : "один раз"), Icons.click("ЛКМ", "Переключить")), (who, click) -> {
            edit(who, yaml -> yaml.set(path + ".repeat", daily ? "ONCE" : "DAILY"));
            renderQuest(holder, who);
        });

        holder.set(28, kit.tile(SellerDesign.CHEST, "Условия", EditorKit.text("Что игрок должен продать", "или заработать, чтобы выполнить"),
                EditorKit.params("Условий", String.valueOf(quest.goals().size())), Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            goals(who, lineId, id);
        });
        holder.set(30, kit.tile(SellerDesign.MONEY_BAG, "Награда", EditorKit.text("Деньги, бонус к выручке,", "предметы и команды"),
                EditorKit.params("Деньги", quest.reward().money() > 0.0 ? money(quest.reward().currency(), quest.reward().money()) : "нет"),
                Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            reward(who, lineId, id);
        });
        holder.set(32, kit.tile(SellerDesign.TROPHY, "Особое задание",
                EditorKit.text("Появляется, только когда пройдены все", "основные задания линии. Для финала"),
                EditorKit.params("Сейчас", EditorKit.onOff(quest.extra())), Icons.click("ЛКМ", "Переключить")), (who, click) -> {
            edit(who, yaml -> yaml.set(path + ".extra", !quest.extra()));
            renderQuest(holder, who);
        });
        holder.set(34, kit.tile(SellerDesign.HOURGLASS, "Сбросить прогресс",
                EditorKit.text("Все игроки начнут это задание заново.", "Нужно после смены условий"), new String[0][],
                Icons.click("ЛКМ", "Сбросить")), (who, click) -> {
            kit.click(who);
            kit.confirm(who, "Сбросить прогресс задания?", List.of(" " + Icons.DIM + "У всех игроков"), () -> {
                quests().forget(quest.key());
                kit.ok(who);
                quest(who, lineId, id);
            }, () -> quest(who, lineId, id));
        });
        holder.set(47, kit.tile(SellerDesign.EYE, "Посмотреть как игрок", EditorKit.text("Откроет окно заданий игрока"),
                new String[0][], Icons.click("ЛКМ", "Открыть")), (who, click) -> {
            kit.click(who);
            plugin.getMenus().openQuests(who, null);
        });
        kit.navigation(holder, "К линии", who -> line(who, lineId), "Задание", "Настройки задания");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    // ------------------------------------------------------------------ what the task asks for

    private void goals(Player player, String lineId, String questId) {
        SellerHolder holder = kit.create(54, "&0Условия задания");
        holder.categoryId = lineId;
        holder.productId = questId;
        renderGoals(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderGoals(SellerHolder holder, Player player) {
        Quests.Quest quest = quests().quest(holder.categoryId, holder.productId);
        if (quest == null) {
            lines(player);
            return;
        }
        String lineId = quest.lineId();
        String id = quest.id();
        String path = questPath(lineId, id) + ".goals";
        holder.clear();
        holder.set(4, kit.tile(SellerDesign.CHEST, "Условия задания",
                EditorKit.text("Все условия должны выполниться вместе.", "Добавьте товар, кликнув предметом", "в своём инвентаре"),
                EditorKit.params("Условий", String.valueOf(quest.goals().size()))));
        for (int i = 0; i < quest.goals().size() && i < GRID_LIMIT; i++) {
            Quests.Goal goal = quest.goals().get(i);
            holder.set(StudioHome.GRID[i], goalCard(goal), (who, click) -> {
                if (click == ClickType.RIGHT) {
                    if (quest.goals().size() <= 1) {
                        kit.fail(who, "&cНужно хотя бы одно условие.");
                        return;
                    }
                    edit(who, yaml -> yaml.set(path + "." + goal.key(), null));
                    renderGoals(holder, who);
                    return;
                }
                kit.click(who);
                String unit = goal.earn() ? "сумму денег" : "сколько штук";
                kit.ask(who, "Введите " + unit + " для условия «" + plain(quests().describe(goal)) + "»", text -> {
                    Double value = number(text);
                    if (value == null || value <= 0.0) kit.fail(who, "&cНужно положительное число.");
                    else edit(who, yaml -> yaml.set(path + "." + goal.key(), goal.earn() ? value : (double) Math.round(value)));
                    goals(who, lineId, id);
                }, () -> goals(who, lineId, id));
            });
        }
        holder.set(38, kit.tile(Material.PAPER, "Любые предметы", EditorKit.text("Продать любые предметы скупщику"),
                new String[0][], Icons.click("ЛКМ", "Добавить")), (who, click) -> addGoal(holder, who, quest, Quests.Goal.ANY, 100));
        holder.set(40, kit.tile(Material.GOLD_INGOT, "Заработать деньги", EditorKit.text("Набрать сумму на продажах"),
                new String[0][], Icons.click("ЛКМ", "Добавить")), (who, click) -> addGoal(holder, who, quest, Quests.Goal.EARN, 1000));
        holder.set(42, kit.tile(SellerDesign.SHOP, "Предметы категории", EditorKit.text("Продать любые товары одной категории"),
                new String[0][], Icons.click("ЛКМ", "Добавить")), (who, click) -> {
            kit.click(who);
            pickCategory(who, lineId, id);
        });
        holder.set(37, kit.tile(SellerDesign.PLUS, "Товар из инвентаря", EditorKit.text("Кликните предметом в своём инвентаре:", "найдётся товар скупщика с ним"),
                new String[0][], Icons.click("Предмет", "Добавить условие")));
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            String key = productKey(item.getType());
            if (key == null) {
                kit.fail(who, "&cТакой предмет скупщик не покупает. Сначала добавьте его в каталог (шаг 3).");
                return;
            }
            addGoal(holder, who, quest, key, 64);
        });
        kit.navigation(holder, "К заданию", who -> quest(who, lineId, id), "Условия", "Что нужно сделать");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    private void addGoal(SellerHolder holder, Player who, Quests.Quest quest, String key, double amount) {
        for (Quests.Goal existing : quest.goals()) {
            if (existing.key().equals(key)) {
                kit.fail(who, "&cТакое условие уже есть: измените его число.");
                return;
            }
        }
        edit(who, yaml -> yaml.set(questPath(quest.lineId(), quest.id()) + ".goals." + key, amount));
        renderGoals(holder, who);
    }

    private ItemStack goalCard(Quests.Goal goal) {
        SellerProduct product = quests().product(goal);
        ItemStack base = new ItemStack(goal.earn() ? Material.GOLD_INGOT : goal.any() ? Material.PAPER
                : goal.category() ? Material.CHEST : product == null ? Material.BARRIER : product.item().getType());
        if (product != null) base = product.item();
        return Icons.decorate(base, "&#F6E58D" + plain(quests().describe(goal)), EditorKit.lore(new String[0],
                EditorKit.params(goal.earn() ? "Сумма" : "Штук", quests().amount(goal, goal.amount())),
                Icons.click("ЛКМ", "Изменить число"), Icons.click("ПКМ", "Убрать условие")));
    }

    /** {@code category/product} of the first product that sells this material, or {@code null}. */
    private String productKey(Material material) {
        for (SellerCategory category : plugin.getRegistry().all()) {
            for (SellerProduct product : category.products()) {
                if (product.item().getType() == material) return category.id() + "/" + product.id();
            }
        }
        return null;
    }

    private void pickCategory(Player player, String lineId, String questId) {
        SellerHolder holder = kit.create(54, "&0Категория для условия");
        holder.categoryId = lineId;
        holder.productId = questId;
        List<SellerCategory> all = plugin.getRegistry().all();
        for (int i = 0; i < all.size() && i < GRID_LIMIT; i++) {
            SellerCategory category = all.get(i);
            holder.set(StudioHome.GRID[i], Icons.decorate(category.icon(), "&#F6E58D" + category.displayName(),
                    EditorKit.lore(new String[]{"Любые товары этой категории"}, new String[0][], Icons.click("ЛКМ", "Выбрать эту"))),
                    (who, click) -> {
                        Quests.Quest quest = quests().quest(lineId, questId);
                        if (quest != null) edit(who, yaml -> yaml.set(questPath(lineId, questId) + ".goals."
                                + Quests.Goal.categoryKey(category.id()), 100.0));
                        goals(who, lineId, questId);
                    });
        }
        kit.navigation(holder, "К условиям", who -> goals(who, lineId, questId), "Категория", "Выбор категории");
        holder.fillEmpty(kit.filler(), 0, 53);
        plugin.openGui(player, holder.getInventory());
    }

    // ------------------------------------------------------------------ what the task pays

    private void reward(Player player, String lineId, String questId) {
        SellerHolder holder = kit.create(54, "&0Награда задания");
        holder.categoryId = lineId;
        holder.productId = questId;
        renderReward(holder, player);
        plugin.openGui(player, holder.getInventory());
    }

    private void renderReward(SellerHolder holder, Player player) {
        Quests.Quest quest = quests().quest(holder.categoryId, holder.productId);
        if (quest == null) {
            lines(player);
            return;
        }
        String lineId = quest.lineId();
        String id = quest.id();
        String path = questPath(lineId, id) + ".reward";
        Quests.Reward reward = quest.reward();
        holder.clear();
        holder.set(4, kit.tile(SellerDesign.MONEY_BAG, "Награда задания",
                EditorKit.text("Выдаётся сама, когда задание выполнено.", "Можно сочетать деньги, предметы и команды"),
                new String[0][]));

        holder.set(10, kit.tile(SellerDesign.GOLD_INGOTS, "Деньги", EditorKit.text("Фиксированная премия"),
                EditorKit.params("Сейчас", reward.money() > 0.0 ? money(reward.currency(), reward.money()) : "нет"),
                Icons.click("ЛКМ", "Ввести сумму"), Icons.click("ПКМ", "Убрать")), (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                edit(who, yaml -> yaml.set(path + ".money", 0.0));
                renderReward(holder, who);
                return;
            }
            kit.ask(who, "Введите сумму награды", text -> {
                Double value = number(text);
                if (value == null || value < 0.0) kit.fail(who, "&cНужно число от нуля.");
                else edit(who, yaml -> yaml.set(path + ".money", value));
                reward(who, lineId, id);
            }, () -> reward(who, lineId, id));
        });
        boolean vault = reward.currency().equalsIgnoreCase("vault");
        holder.set(12, kit.tile(SellerDesign.PERCENT, "Валюта награды", EditorKit.text("Деньги или поинты"),
                EditorKit.params("Сейчас", vault ? "деньги (Vault)" : "поинты (PlayerPoints)"), Icons.click("ЛКМ", "Переключить")), (who, click) -> {
            edit(who, yaml -> yaml.set(path + ".currency", vault ? "playerpoints" : "vault"));
            renderReward(holder, who);
        });
        holder.set(14, kit.tile(SellerDesign.DIAMOND, "Бонус к выручке",
                EditorKit.text("×1.5 даёт +50% к тому, что игрок", "заработал на этом задании"),
                EditorKit.params("Сейчас", reward.bonus() > 1.0 ? "×" + EditorKit.number(reward.bonus()) : "нет"),
                Icons.click("ЛКМ", "Ввести множитель"), Icons.click("ПКМ", "Убрать")), (who, click) -> {
            kit.click(who);
            if (click == ClickType.RIGHT) {
                edit(who, yaml -> yaml.set(path + ".bonus", 1.0));
                renderReward(holder, who);
                return;
            }
            kit.ask(who, "Введите множитель, например 1.5", text -> {
                Double value = number(text);
                if (value == null || value < 1.0) kit.fail(who, "&cМножитель от 1.");
                else edit(who, yaml -> yaml.set(path + ".bonus", value));
                reward(who, lineId, id);
            }, () -> reward(who, lineId, id));
        });
        holder.set(16, kit.tile(SellerDesign.REWARD_COMMAND, "Команды",
                EditorKit.text("Команды консоли, {player} - ник.", "Например: give {player} diamond 3"),
                EditorKit.params("Сейчас", reward.commands().isEmpty() ? "нет" : reward.commands().size() + " шт."),
                Icons.click("ЛКМ", "Добавить"), Icons.click("ПКМ", "Убрать последнюю")), (who, click) -> {
            kit.click(who);
            List<String> next = new ArrayList<>(reward.commands());
            if (click == ClickType.RIGHT) {
                if (!next.isEmpty()) next.remove(next.size() - 1);
                edit(who, yaml -> yaml.set(path + ".commands", next));
                renderReward(holder, who);
            } else if (click == ClickType.LEFT) {
                kit.ask(who, "Введите команду без /, например give {player} diamond 3", text -> {
                    next.add(text);
                    edit(who, yaml -> yaml.set(path + ".commands", next));
                    reward(who, lineId, id);
                }, () -> reward(who, lineId, id));
            }
        });

        holder.set(27, kit.section("Предметы", "Кликните предметом в своём инвентаре"));
        List<ItemStack> items = reward.items();
        for (int i = 0; i < items.size() && i < 7; i++) {
            ItemStack item = items.get(i);
            int index = i;
            holder.set(28 + i, Icons.withExtraLore(item, Icons.colorize(List.of("", Icons.TEXT + " Штук: " + Icons.VALUE + item.getAmount(), "",
                    Icons.click("ЛКМ", "Штук +1 (Shift: +10)"), Icons.click("ПКМ", "Убрать")))), (who, click) -> {
                List<ItemStack> next = new ArrayList<>(items);
                if (click == ClickType.RIGHT || click == ClickType.SHIFT_RIGHT) {
                    next.remove(index);
                } else {
                    ItemStack changed = item.clone();
                    int step = click == ClickType.SHIFT_LEFT ? 10 : 1;
                    changed.setAmount(item.getAmount() + step > 64 ? 1 : item.getAmount() + step);
                    next.set(index, changed);
                }
                saveItems(who, quest, next);
                renderReward(holder, who);
            });
        }
        holder.onBottomClick((who, item) -> {
            if (!ItemFactory.isRealItem(item)) return;
            if (items.size() >= 7) {
                kit.fail(who, "&cМаксимум семь предметов в награде.");
                return;
            }
            List<ItemStack> next = new ArrayList<>(items);
            ItemStack copy = item.clone();
            copy.setAmount(Math.max(1, Math.min(64, item.getAmount())));
            next.add(copy);
            saveItems(who, quest, next);
            renderReward(holder, who);
        });
        kit.navigation(holder, "К заданию", who -> quest(who, lineId, id), "Награда", "Что получит игрок");
        holder.fillEmpty(kit.filler(), 0, 53);
    }

    private void saveItems(Player who, Quests.Quest quest, List<ItemStack> items) {
        String base = questPath(quest.lineId(), quest.id()) + ".reward.items";
        edit(who, yaml -> {
            yaml.set(base, null);
            if (items.isEmpty()) return;
            ConfigurationSection section = yaml.createSection(base);
            for (int i = 0; i < items.size(); i++) {
                ItemFactory.writeExactItem(section, String.valueOf(i), items.get(i));
                section.set(i + ".amount", items.get(i).getAmount());
            }
        });
    }
}
