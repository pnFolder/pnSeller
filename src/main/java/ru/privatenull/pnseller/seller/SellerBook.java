package ru.privatenull.pnseller.seller;

import ru.privatenull.pnseller.integration.Log;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/** Loads every {@code sellers/*.yml}. */
public final class SellerBook {

    private final JavaPlugin plugin;
    private final File directory;
    private static final int HISTORY_DEPTH = 10;

    private volatile Map<String, Seller> sellers = new LinkedHashMap<>();
    private final Map<String, Deque<String>> history = new java.util.concurrent.ConcurrentHashMap<>();

    public SellerBook(JavaPlugin plugin) {
        this.plugin = plugin;
        this.directory = new File(plugin.getDataFolder(), "sellers");
    }

    public boolean reload() {
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) return false;
        java.util.Arrays.sort(files);
        Map<String, Seller> loaded = new LinkedHashMap<>();
        for (File file : files) {
            String name = file.getName();
            String id = name.substring(0, name.length() - 4).toLowerCase(Locale.ROOT);
            try {
                loaded.put(id, Seller.read(id, YamlConfiguration.loadConfiguration(file)));
            } catch (RuntimeException failure) {
                Log.error("Скупщик " + name + " не загружен", failure);
            }
        }
        sellers = loaded;
        return true;
    }

    private File file(String id) {
        return new File(directory, id + ".yml");
    }

    /** Creates {@code sellers/<id>.yml} with the default schematic of the type; {@code false} if it exists or fails. */
    public boolean create(String rawId, SellerType type) {
        String id = rawId == null ? "" : rawId.trim().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_-]{1,32}") || get(id) != null || file(id).exists()) return false;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("type", type.name());
        yaml.set("enabled", true);
        yaml.set("title", type == SellerType.HUB ? "&0Скупщики" : "&0Скупщик · " + id);
        yaml.set("permission", "");
        yaml.set("commands", List.of());
        yaml.set("categories", List.of());
        if (type == SellerType.HUB) yaml.set("sellers", List.of());
        yaml.set("icon.material", type == SellerType.DEPOSIT ? "HOPPER" : type == SellerType.HUB ? "NETHER_STAR" : "EMERALD");
        yaml.set("icon.name", "&#5FD7FF" + id);
        yaml.set("layout.empty-fill", "#");
        yaml.set("layout.pattern", patternOf(type));
        yaml.set("items.#.material", "GRAY_STAINED_GLASS_PANE");
        yaml.set("items.#.name", " ");
        if (!ru.privatenull.pnseller.support.config.AtomicYamlStore.save(yaml, file(id), plugin.getLogger())) return false;
        reload();
        return true;
    }

    public static List<String> patternOf(SellerType type) {
        return type.defaultLayout().toRows();
    }

    public boolean delete(String id) {
        File target = file(id);
        boolean gone = !target.exists() || target.delete();
        if (gone) {
            history.remove(id);
            reload();
        }
        return gone;
    }

    /** Applies a change to the YAML file of a seller, saves it atomically and reloads all sellers. */
    public boolean edit(String id, java.util.function.Consumer<YamlConfiguration> change) {
        File target = file(id);
        if (!target.isFile()) return false;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(target);
        String before = yaml.saveToString();
        change.accept(yaml);
        if (yaml.saveToString().equals(before)) return true;
        boolean saved = ru.privatenull.pnseller.support.config.AtomicYamlStore.save(yaml, target, plugin.getLogger());
        if (saved) {
            Deque<String> stack = history.computeIfAbsent(id, key -> new ArrayDeque<>());
            synchronized (stack) {
                stack.push(before);
                while (stack.size() > HISTORY_DEPTH) stack.removeLast();
            }
            reload();
        }
        return saved;
    }

    /** How many edits of this seller can still be taken back. */
    public int undoDepth(String id) {
        Deque<String> stack = history.get(id);
        if (stack == null) return 0;
        synchronized (stack) {
            return stack.size();
        }
    }

    /** Puts the seller file back to how it was before its last edit. */
    public boolean undo(String id) {
        Deque<String> stack = history.get(id);
        if (stack == null) return false;
        String previous;
        synchronized (stack) {
            previous = stack.peek();
        }
        if (previous == null) return false;
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(previous);
        } catch (org.bukkit.configuration.InvalidConfigurationException failure) {
            return false;
        }
        if (!ru.privatenull.pnseller.support.config.AtomicYamlStore.save(yaml, file(id), plugin.getLogger())) return false;
        synchronized (stack) {
            stack.pop();
        }
        reload();
        return true;
    }

    /** Copies a section of one YAML tree into another, value by value, so no live section object is shared. */
    public static void copy(org.bukkit.configuration.ConfigurationSection from, String path,
                            org.bukkit.configuration.ConfigurationSection to) {
        org.bukkit.configuration.ConfigurationSection source = from.getConfigurationSection(path);
        if (source == null) return;
        for (String key : source.getKeys(true)) {
            if (!source.isConfigurationSection(key)) to.set(path + "." + key, source.get(key));
        }
    }

    /** Replaces the look of a seller with a template: type, mode, grid and decor; pins are cleared. */
    public boolean applyTemplate(String id, Template template) {
        return edit(id, yaml -> {
            yaml.set("type", template.type().name());
            yaml.set("mode", template.mode() == Seller.Shelf.AUTO ? null : template.mode().name());
            yaml.set("pins", null);
            yaml.set("layout", null);
            yaml.set("items", null);
            copy(template.source(), "layout", yaml);
            copy(template.source(), "items", yaml);
            copy(template.source(), "budget", yaml);
            if (template.type() == SellerType.HUB && !yaml.contains("sellers")) yaml.set("sellers", List.of());
        });
    }

    /** A copy of the seller's YAML as stored on disk, or {@code null}. */
    public YamlConfiguration yamlOf(String id) {
        File target = file(id);
        return target.isFile() ? YamlConfiguration.loadConfiguration(target) : null;
    }

    /** Creates a seller from a template: its type, mode, grid and decor; everything else gets sensible defaults. */
    public boolean createFrom(String rawId, Template template) {
        String id = rawId == null ? "" : rawId.trim().toLowerCase(Locale.ROOT);
        if (!id.matches("[a-z0-9_-]{1,32}") || get(id) != null || file(id).exists()) return false;
        YamlConfiguration yaml = new YamlConfiguration();
        SellerType type = template.type();
        yaml.set("type", type.name());
        if (template.mode() != Seller.Shelf.AUTO) {
            yaml.set("mode", template.mode().name());
        }
        yaml.set("enabled", true);
        yaml.set("title", type == SellerType.HUB ? "&0Скупщики" : "&0Скупщик · " + id);
        yaml.set("permission", "");
        yaml.set("commands", List.of());
        yaml.set("categories", List.of());
        if (type == SellerType.HUB) yaml.set("sellers", List.of());
        yaml.set("icon.material", template.icon().name());
        yaml.set("icon.name", "&#5FD7FF" + id);
        copy(template.source(), "layout", yaml);
        copy(template.source(), "items", yaml);
        copy(template.source(), "budget", yaml);
        if (!ru.privatenull.pnseller.support.config.AtomicYamlStore.save(yaml, file(id), plugin.getLogger())) return false;
        reload();
        return true;
    }

    public List<Seller> all() {
        return List.copyOf(sellers.values());
    }

    public Seller get(String id) {
        return id == null ? null : sellers.get(id.toLowerCase(Locale.ROOT));
    }

    /** The seller opened by a bare {@code /pnseller}: {@code default-seller} from config.yml, else the first one. */
    public Seller main() {
        Seller configured = get(plugin.getConfig().getString("default-seller", "main"));
        if (configured != null && configured.enabled()) return configured;
        for (Seller seller : sellers.values()) if (seller.enabled()) return seller;
        return null;
    }

    /** The seller that claims {@code command} (without slash) as one of its own, or {@code null}. */
    public Seller byCommand(String command) {
        String wanted = command.toLowerCase(Locale.ROOT);
        for (Seller seller : sellers.values()) {
            if (seller.enabled() && seller.commands().contains(wanted)) return seller;
        }
        return null;
    }

    /** Sellers shown on a hub: the ones it lists, or all enabled non-hub sellers. */
    public List<Seller> linked(Seller hub) {
        List<Seller> result = new ArrayList<>();
        if (!hub.links().isEmpty()) {
            for (String id : hub.links()) {
                Seller found = get(id);
                if (found != null && found.enabled() && found != hub) result.add(found);
            }
            return result;
        }
        for (Seller seller : sellers.values()) {
            if (seller.enabled() && seller.type() != SellerType.HUB) result.add(seller);
        }
        return result;
    }
}
