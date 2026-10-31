package ru.privatenull.pnseller.quest;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.support.config.AtomicYamlStore;
import ru.privatenull.pnseller.support.economy.EconomyService;
import ru.privatenull.pnseller.support.item.ItemFactory;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Quests: lines of tasks that players complete by selling. A line opens in order (each task after the previous one) or
 * all at once, may need other lines to be finished first, and may hold an extra task that appears when the rest is done.
 * A task asks for sales (one product, a whole category, anything, or a sum of money) and pays money, items and commands.
 * Daily tasks start over at midnight, one-time tasks are done for good.
 */
public final class Quests {

    public enum Mode {
        SEQUENTIAL, OPEN;

        public static Mode parse(String value) {
            return "OPEN".equalsIgnoreCase(value == null ? "" : value.trim()) ? OPEN : SEQUENTIAL;
        }
    }

    public enum Repeat {
        ONCE, DAILY;

        public static Repeat parse(String value) {
            return "DAILY".equalsIgnoreCase(value == null ? "" : value.trim()) ? DAILY : ONCE;
        }
    }

    public enum Status { LOCKED, ACTIVE, DONE }

    /**
     * What a task asks for. The key is {@code category/product} for one product, {@code cat:<category>} for any item
     * of a category, {@code any} for any item, or {@code earn} for money earned from sales.
     */
    public record Goal(String key, double amount) {
        public static final String ANY = "any";
        public static final String EARN = "earn";
        private static final String CATEGORY = "cat:";

        public static String categoryKey(String categoryId) {
            return CATEGORY + categoryId;
        }

        public boolean any() {
            return ANY.equals(key);
        }

        public boolean earn() {
            return EARN.equals(key);
        }

        public boolean category() {
            return key.startsWith(CATEGORY);
        }

        public String categoryId() {
            return category() ? key.substring(CATEGORY.length()) : "";
        }

        public boolean product() {
            return !any() && !earn() && !category() && key.indexOf('/') > 0;
        }

        /** True when a sale of {@code amount} items of {@code productKey} in {@code categoryId} counts for this goal. */
        public boolean matches(String categoryId, String productKey) {
            if (earn()) return false;
            if (any()) return true;
            if (category()) return categoryId().equals(categoryId);
            return key.equals(productKey);
        }
    }

    public record Reward(double money, String currency, double bonus, List<ItemStack> items, List<String> commands) {
        public boolean empty() {
            return money <= 0.0 && bonus <= 1.0 && items.isEmpty() && commands.isEmpty();
        }
    }

    public record Quest(String id, String lineId, String name, Material icon, List<String> description, Repeat repeat,
                        boolean extra, List<Goal> goals, Reward reward) {
        public String key() {
            return lineId + "/" + id;
        }
    }

    public record Line(String id, String name, Material icon, List<String> description, Mode mode, List<String> requires,
                       String permission, List<String> commands, List<Quest> quests) {
        /** Tasks that must be done for the line to count as finished; the extra ones are a bonus on top. */
        public List<Quest> main() {
            List<Quest> result = new ArrayList<>();
            for (Quest quest : quests) if (!quest.extra()) result.add(quest);
            return result.isEmpty() ? quests : result;
        }
    }

    /** One player's standing in one task. */
    private static final class State {
        String day = "";
        boolean done;
        double earned;
        final Map<String, Double> progress = new HashMap<>();

        void reset(String today) {
            day = today;
            done = false;
            earned = 0.0;
            progress.clear();
        }

        boolean blank() {
            return !done && earned <= 0.0 && progress.isEmpty();
        }
    }

    private static final String ID_PATTERN = "[a-z0-9_-]{1,32}";

    private final PnSellerPlugin plugin;
    private final File file;
    private final File dataFile;
    private volatile Map<String, Line> lines = new LinkedHashMap<>();
    private volatile List<String> commands = List.of();
    private final Map<UUID, Map<String, State>> data = new ConcurrentHashMap<>();
    private final Object saveLock = new Object();
    private volatile boolean dirty;

    public Quests(PnSellerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "quests.yml");
        this.dataFile = new File(plugin.getDataFolder(), "quests-data.yml");
    }

    public static boolean validId(String id) {
        return id != null && id.matches(ID_PATTERN);
    }

    // ------------------------------------------------------------------ config

    /** Reads quests.yml; the first run converts the old orders.yml or copies the bundled examples. */
    public void load() {
        File legacy = new File(plugin.getDataFolder(), "orders.yml");
        if (!file.isFile() && legacy.isFile()) migrateOrders(legacy);
        if (!file.isFile()) plugin.saveResource("quests.yml", false);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        lines = parse(yaml, plugin.getLogger());
        commands = commandList(yaml);
    }

    /** Reads the saved progress of every player; called once at startup. */
    public void loadData() {
        data.clear();
        if (!dataFile.isFile()) return;
        ConfigurationSection players = YamlConfiguration.loadConfiguration(dataFile).getConfigurationSection("players");
        if (players == null) return;
        for (String key : players.getKeys(false)) {
            UUID id;
            try {
                id = UUID.fromString(key);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            ConfigurationSection entry = players.getConfigurationSection(key);
            if (entry == null) continue;
            Map<String, State> states = new ConcurrentHashMap<>();
            for (String questKey : entry.getKeys(false)) {
                ConfigurationSection section = entry.getConfigurationSection(questKey);
                if (section == null) continue;
                State state = new State();
                state.day = section.getString("day", "");
                state.done = section.getBoolean("done");
                state.earned = section.getDouble("earned");
                ConfigurationSection progress = section.getConfigurationSection("progress");
                if (progress != null) for (String goal : progress.getKeys(false)) state.progress.put(goal, progress.getDouble(goal));
                states.put(questKey, state);
            }
            if (!states.isEmpty()) data.put(id, states);
        }
    }

    /** Builds the lines from a quests.yml document; problems are logged and the broken entry is skipped. */
    public static Map<String, Line> parse(YamlConfiguration yaml, Logger log) {
        List<Line> loaded = new ArrayList<>();
        ConfigurationSection root = yaml.getConfigurationSection("lines");
        if (root != null) {
            int index = 0;
            Map<String, Integer> orders = new HashMap<>();
            for (String id : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(id);
                if (section == null || !section.getBoolean("enabled", true)) continue;
                if (!validId(id)) {
                    log.warning("Линия заданий " + id + " пропущена: id из a-z, 0-9, _ и -, до 32 символов.");
                    continue;
                }
                Line line = parseLine(id, section, log);
                if (line.quests().isEmpty()) {
                    log.warning("Линия заданий " + id + " пропущена: в ней нет ни одного задания.");
                    continue;
                }
                orders.put(id, section.getInt("order", index++));
                loaded.add(line);
            }
            loaded.sort(Comparator.comparingInt((Line line) -> orders.get(line.id())));
        }
        Map<String, Line> result = new LinkedHashMap<>();
        for (Line line : loaded) result.put(line.id(), line);
        return result;
    }

    private static Line parseLine(String id, ConfigurationSection section, Logger log) {
        Repeat defaultRepeat = Repeat.parse(section.getString("repeat"));
        List<Quest> quests = new ArrayList<>();
        Map<String, Integer> orders = new HashMap<>();
        ConfigurationSection entries = section.getConfigurationSection("quests");
        if (entries != null) {
            int index = 0;
            for (String questId : entries.getKeys(false)) {
                ConfigurationSection entry = entries.getConfigurationSection(questId);
                if (entry == null || !entry.getBoolean("enabled", true)) continue;
                if (!validId(questId)) {
                    log.warning("Задание " + id + "/" + questId + " пропущено: id из a-z, 0-9, _ и -, до 32 символов.");
                    continue;
                }
                Quest quest = parseQuest(id, questId, entry, defaultRepeat, log);
                if (quest == null) continue;
                orders.put(questId, entry.getInt("order", index++));
                quests.add(quest);
            }
            quests.sort(Comparator.comparingInt((Quest quest) -> orders.get(quest.id())));
        }
        return new Line(id, section.getString("name", id), material(section.getString("icon"), Material.BOOK),
                section.getStringList("description"), Mode.parse(section.getString("mode")),
                List.copyOf(section.getStringList("requires")), section.getString("permission", ""), commandList(section), List.copyOf(quests));
    }

    private static Quest parseQuest(String lineId, String id, ConfigurationSection entry, Repeat defaultRepeat, Logger log) {
        List<Goal> goals = new ArrayList<>();
        ConfigurationSection need = entry.getConfigurationSection("goals");
        if (need != null) for (String key : need.getKeys(false)) {
            double amount = need.getDouble(key);
            if (amount > 0.0) goals.add(new Goal(key, amount));
        }
        if (goals.isEmpty()) {
            log.warning("Задание " + lineId + "/" + id + " пропущено: в goals нет ни одного условия.");
            return null;
        }
        List<ItemStack> items = new ArrayList<>();
        ConfigurationSection stored = entry.getConfigurationSection("reward.items");
        if (stored != null) for (String key : stored.getKeys(false)) {
            try {
                ItemStack item = ItemFactory.fromSection(stored.getConfigurationSection(key));
                if (!ItemFactory.isRealItem(item)) continue;
                item.setAmount(Math.max(1, Math.min(64, stored.getInt(key + ".amount", 1))));
                items.add(item);
            } catch (RuntimeException | LinkageError failure) {
                log.warning("Предмет награды " + lineId + "/" + id + "/" + key + " не прочитан: " + failure.getMessage());
            }
        }
        Reward reward = new Reward(Math.max(0.0, entry.getDouble("reward.money")), entry.getString("reward.currency", "vault"),
                Math.max(1.0, entry.getDouble("reward.bonus", 1.0)), List.copyOf(items), entry.getStringList("reward.commands"));
        return new Quest(id, lineId, entry.getString("name", id), material(entry.getString("icon"), Material.PAPER),
                entry.getStringList("description"), Repeat.parse(entry.getString("repeat", defaultRepeat.name())),
                entry.getBoolean("extra"), List.copyOf(goals), reward);
    }

    /** Commands (lower case, without a slash) listed under {@code commands} of a section. */
    public static List<String> commandList(ConfigurationSection section) {
        List<String> result = new ArrayList<>();
        for (String command : section.getStringList("commands")) {
            String clean = command.trim().toLowerCase(Locale.ROOT).replace("/", "");
            if (!clean.isEmpty() && !clean.contains(" ") && !result.contains(clean)) result.add(clean);
        }
        return List.copyOf(result);
    }

    private static Material material(String name, Material fallback) {
        Material material = name == null ? null : Material.matchMaterial(name);
        return material == null ? fallback : material;
    }

    private void migrateOrders(File legacy) {
        YamlConfiguration source = YamlConfiguration.loadConfiguration(legacy);
        ConfigurationSection orders = source.getConfigurationSection("orders");
        if (orders == null) return;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("lines.daily.name", "&#F6E58DЗаказы на день");
        yaml.set("lines.daily.icon", "WRITABLE_BOOK");
        yaml.set("lines.daily.mode", "OPEN");
        yaml.set("lines.daily.repeat", "DAILY");
        for (String id : orders.getKeys(false)) {
            String path = "lines.daily.quests." + id.toLowerCase(Locale.ROOT);
            yaml.set(path + ".name", orders.getString(id + ".name", id));
            yaml.set(path + ".icon", orders.getString(id + ".icon", "PAPER"));
            ConfigurationSection need = orders.getConfigurationSection(id + ".need");
            if (need != null) for (String key : need.getKeys(false)) yaml.set(path + ".goals." + key, need.getInt(key));
            yaml.set(path + ".reward.bonus", orders.getDouble(id + ".bonus", 1.0));
            yaml.set(path + ".reward.money", orders.getDouble(id + ".reward.money"));
            yaml.set(path + ".reward.currency", orders.getString(id + ".reward.currency", "vault"));
            yaml.set(path + ".reward.commands", orders.getStringList(id + ".reward.commands"));
        }
        if (AtomicYamlStore.save(yaml, file, plugin.getLogger())) {
            File backup = new File(plugin.getDataFolder(), "orders.yml.migrated");
            if (!legacy.renameTo(backup)) plugin.getLogger().warning("Не удалось переименовать orders.yml после переноса.");
            plugin.getLogger().info("Заказы из orders.yml перенесены в quests.yml (линия daily).");
        }
    }

    /** Applies {@code change} to quests.yml, saves it and reloads; {@code false} when the file could not be written. */
    public boolean edit(Consumer<YamlConfiguration> change) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        change.accept(yaml);
        if (!AtomicYamlStore.save(yaml, file, plugin.getLogger())) return false;
        lines = parse(yaml, plugin.getLogger());
        commands = commandList(yaml);
        return true;
    }

    // ------------------------------------------------------------------ lookup

    public List<Line> lines() {
        return List.copyOf(lines.values());
    }

    /** Commands that open the whole quest window, set at the top of quests.yml. */
    public List<String> commands() {
        return commands;
    }

    /** True when {@code label} is a command of the quest window or of one of its lines. */
    public boolean claims(String label) {
        return commands.contains(label) || lineByCommand(label) != null;
    }

    /** The line that opens by this command, or {@code null}. */
    public Line lineByCommand(String label) {
        for (Line line : lines.values()) if (line.commands().contains(label)) return line;
        return null;
    }

    public Line line(String id) {
        return id == null ? null : lines.get(id);
    }

    public Quest quest(String lineId, String questId) {
        Line line = line(lineId);
        if (line == null || questId == null) return null;
        for (Quest quest : line.quests()) if (quest.id().equals(questId)) return quest;
        return null;
    }

    /** Lines the player may see: those without a permission, or with one the player has. */
    public List<Line> visibleTo(Player player) {
        List<Line> result = new ArrayList<>();
        for (Line line : lines.values()) {
            if (line.permission().isBlank() || player.hasPermission(line.permission())) result.add(line);
        }
        return result;
    }

    public int questCount() {
        int total = 0;
        for (Line line : lines.values()) total += line.quests().size();
        return total;
    }

    /** The product a goal points at, or {@code null} for goals that name no single product or point at a deleted one. */
    public SellerProduct product(Goal goal) {
        if (!goal.product()) return null;
        int slash = goal.key().indexOf('/');
        SellerCategory category = plugin.getRegistry().category(goal.key().substring(0, slash));
        return category == null ? null : category.product(goal.key().substring(slash + 1));
    }

    /** True when every goal still points at something that exists. */
    public boolean valid(Quest quest) {
        for (Goal goal : quest.goals()) {
            if (goal.product() && product(goal) == null) return false;
            if (goal.category() && plugin.getRegistry().category(goal.categoryId()) == null) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ state

    private State state(UUID id, Quest quest) {
        State state = data.computeIfAbsent(id, key -> new ConcurrentHashMap<>()).computeIfAbsent(quest.key(), key -> new State());
        if (quest.repeat() == Repeat.DAILY) {
            String today = LocalDate.now().toString();
            if (!today.equals(state.day)) {
                if (!state.blank()) dirty = true;
                state.reset(today);
            }
        }
        return state;
    }

    public boolean done(UUID id, Quest quest) {
        return state(id, quest).done;
    }

    public double progress(UUID id, Quest quest, Goal goal) {
        State state = state(id, quest);
        return state.done ? goal.amount() : Math.min(goal.amount(), state.progress.getOrDefault(goal.key(), 0.0));
    }

    public Status status(UUID id, Quest quest) {
        if (done(id, quest)) return Status.DONE;
        return lockReason(id, quest) == null ? Status.ACTIVE : Status.LOCKED;
    }

    /** Why the task is closed right now ("finish X first"), or {@code null} when it is open. */
    public String lockReason(UUID id, Quest quest) {
        Line line = lines.get(quest.lineId());
        if (line == null) return "Линия заданий удалена";
        String closed = lineLock(id, line);
        if (closed != null) return closed;
        if (quest.extra()) {
            for (Quest other : line.main()) {
                if (other != quest && !other.extra() && !done(id, other)) return "Появится, когда пройдены основные задания линии";
            }
            return null;
        }
        if (line.mode() == Mode.SEQUENTIAL) {
            for (Quest other : line.quests()) {
                if (other == quest) break;
                if (!other.extra() && !done(id, other)) return "Сначала выполните «" + other.name() + "»";
            }
        }
        return null;
    }

    /** Why the whole line is closed ("finish line Y first"), or {@code null} when it is open. */
    public String lineLock(UUID id, Line line) {
        for (String required : line.requires()) {
            Line other = lines.get(required);
            if (other != null && !complete(id, other)) return "Сначала пройдите линию «" + other.name() + "»";
        }
        return null;
    }

    /** A line is finished when all its main tasks are done. */
    public boolean complete(UUID id, Line line) {
        List<Quest> main = line.main();
        if (main.isEmpty()) return false;
        for (Quest quest : main) if (!done(id, quest)) return false;
        return true;
    }

    /** {done, total} over every task of the line, extras included. */
    public int[] counts(UUID id, Line line) {
        int done = 0;
        for (Quest quest : line.quests()) if (done(id, quest)) done++;
        return new int[]{done, line.quests().size()};
    }

    // ------------------------------------------------------------------ sales

    /** Called after a sale: advances every open task this sale counts for and pays the ones it completes. */
    public void onSold(Player player, String categoryId, String productKey, int amount, double total) {
        UUID id = player.getUniqueId();
        List<Quest> open = new ArrayList<>();
        for (Line line : lines.values()) {
            if (!line.permission().isBlank() && !player.hasPermission(line.permission())) continue;
            for (Quest quest : line.quests()) if (status(id, quest) == Status.ACTIVE) open.add(quest);
        }
        for (Quest quest : open) {
            State state = state(id, quest);
            boolean touched = false;
            for (Goal goal : quest.goals()) {
                if (goal.matches(categoryId, productKey)) {
                    touched = true;
                    add(state, goal, amount);
                } else if (goal.earn()) {
                    add(state, goal, total);
                }
            }
            if (!touched && !hasEarnGoal(quest)) continue;
            if (touched) state.earned += total;
            dirty = true;
            if (finished(id, quest, state)) complete(player, quest, state);
        }
    }

    private static boolean hasEarnGoal(Quest quest) {
        for (Goal goal : quest.goals()) if (goal.earn()) return true;
        return false;
    }

    private static void add(State state, Goal goal, double value) {
        state.progress.merge(goal.key(), value, Double::sum);
        if (state.progress.get(goal.key()) > goal.amount()) state.progress.put(goal.key(), goal.amount());
    }

    private boolean finished(UUID id, Quest quest, State state) {
        for (Goal goal : quest.goals()) if (state.progress.getOrDefault(goal.key(), 0.0) + 1e-9 < goal.amount()) return false;
        return true;
    }

    private void complete(Player player, Quest quest, State state) {
        UUID id = player.getUniqueId();
        Set<String> before = openKeys(id, quest.lineId());
        state.done = true;
        state.day = LocalDate.now().toString();
        dirty = true;
        Set<String> after = openKeys(id, null);
        after.removeAll(before);

        Reward reward = quest.reward();
        double money = Math.round((reward.money() + Math.max(0.0, reward.bonus() - 1.0) * state.earned) * 100.0) / 100.0;
        List<String> parts = new ArrayList<>();
        if (money > 0.0) {
            EconomyService.Currency currency = plugin.getEconomies().find(reward.currency());
            if (currency.available() && currency.supports(money) && currency.deposit(player, money)) {
                parts.add(plugin.formatMoney(reward.currency(), money));
            }
        }
        int pieces = 0;
        for (ItemStack item : reward.items()) {
            for (ItemStack left : player.getInventory().addItem(item.clone()).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), left);
            }
            pieces += item.getAmount();
        }
        if (pieces > 0) parts.add(pieces + " предм.");
        for (String command : reward.commands()) {
            String line = command.startsWith("/") ? command.substring(1) : command;
            line = line.replace("{player}", player.getName()).replace("{quest}", quest.key());
            if (line.isBlank()) continue;
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line);
            } catch (RuntimeException failure) {
                plugin.getLogger().warning("Команда награды " + quest.key() + " не выполнена: " + failure.getMessage());
            }
        }
        player.sendMessage(plugin.getMessages().text("quest-done", "quest", quest.name(),
                "reward", parts.isEmpty() ? "—" : String.join(", ", parts)));
        plugin.playSound(player, "sell");
        for (String key : after) {
            Quest opened = byKey(key);
            if (opened != null) player.sendMessage(plugin.getMessages().text("quest-unlocked", "quest", opened.name()));
        }
    }

    /** Keys of the tasks that are open right now, in one line or in all of them when {@code lineId} is null. */
    private Set<String> openKeys(UUID id, String lineId) {
        Set<String> result = new LinkedHashSet<>();
        for (Line line : lines.values()) {
            if (lineId != null && !line.id().equals(lineId)) continue;
            for (Quest quest : line.quests()) if (status(id, quest) == Status.ACTIVE) result.add(quest.key());
        }
        return result;
    }

    private Quest byKey(String key) {
        int slash = key.indexOf('/');
        return slash < 0 ? null : quest(key.substring(0, slash), key.substring(slash + 1));
    }

    // ------------------------------------------------------------------ admin

    /** Forgets everything a player has done in one task, or in all of them when {@code questKey} is null. */
    public void reset(UUID id, String questKey) {
        Map<String, State> states = data.get(id);
        if (states == null) return;
        if (questKey == null) states.clear();
        else states.remove(questKey);
        dirty = true;
    }

    /** Forgets the progress of every player in a quest that was edited or deleted. */
    public void forget(String questKeyPrefix) {
        for (Map<String, State> states : data.values()) states.keySet().removeIf(key -> key.startsWith(questKeyPrefix));
        dirty = true;
    }

    // ------------------------------------------------------------------ text

    /** A goal in words: what to do, without the progress. */
    public String describe(Goal goal) {
        if (goal.earn()) return "Заработать на продажах";
        if (goal.any()) return "Продать любые предметы";
        if (goal.category()) {
            SellerCategory category = plugin.getRegistry().category(goal.categoryId());
            return "Продать из «" + (category == null ? goal.categoryId() : ru.privatenull.pnseller.support.text.ColorUtil
                    .colorize(category.displayName()).replaceAll("§.", "")) + "»";
        }
        SellerProduct product = product(goal);
        return product == null ? "Товар удалён: " + goal.key() : "Продать " + plugin.itemName(product.item());
    }

    /** A goal's number: pieces for sales, money for earnings. */
    public String amount(Goal goal, double value) {
        if (goal.earn()) return plugin.formatMoney("vault", value);
        return String.valueOf(Math.round(value));
    }

    // ------------------------------------------------------------------ saving

    public void save(boolean blocking) {
        if (!dirty && !blocking) return;
        dirty = false;
        YamlConfiguration yaml = new YamlConfiguration();
        ConfigurationSection players = yaml.createSection("players");
        for (Map.Entry<UUID, Map<String, State>> entry : data.entrySet()) {
            ConfigurationSection target = null;
            for (Map.Entry<String, State> quest : entry.getValue().entrySet()) {
                State state = quest.getValue();
                if (state.blank()) continue;
                if (target == null) target = players.createSection(entry.getKey().toString());
                ConfigurationSection section = target.createSection(quest.getKey());
                section.set("day", state.day);
                if (state.done) section.set("done", true);
                if (state.earned > 0.0) section.set("earned", state.earned);
                if (!state.progress.isEmpty()) {
                    ConfigurationSection progress = section.createSection("progress");
                    state.progress.forEach(progress::set);
                }
            }
        }
        Runnable write = () -> {
            synchronized (saveLock) {
                if (!AtomicYamlStore.save(yaml, dataFile, plugin.getLogger())) dirty = true;
            }
        };
        if (blocking) write.run();
        else plugin.tasks().async(write);
    }
}
