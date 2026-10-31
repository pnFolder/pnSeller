package ru.privatenull.pnseller.seller;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import ru.privatenull.pnseller.support.config.AtomicYamlStore;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/** The gallery of schematics: bundled ones are copied to {@code templates/} once, admins add their own beside them. */
public final class TemplateLibrary {

    public static final List<String> BUNDLED = List.of("classic", "sidebar", "exchange", "lite");

    private final JavaPlugin plugin;
    private final File directory;
    private volatile Map<String, Template> templates = new LinkedHashMap<>();

    public TemplateLibrary(JavaPlugin plugin) {
        this.plugin = plugin;
        this.directory = new File(plugin.getDataFolder(), "templates");
    }

    private static final String BUNDLE_VERSION = "5";

    /** Adds bundled templates that are missing; an edited or deleted-on-purpose file is never overwritten twice. */
    public void installDefaults() {
        File marker = new File(directory, ".bundle");
        try {
            if (marker.isFile() && BUNDLE_VERSION.equals(java.nio.file.Files.readString(marker.toPath()).trim())) return;
        } catch (java.io.IOException ignored) {
            // fall through and install
        }
        for (String id : BUNDLED) {
            if (!new File(directory, id + ".yml").exists()) plugin.saveResource("templates/" + id + ".yml", false);
        }
        try {
            java.nio.file.Files.writeString(marker.toPath(), BUNDLE_VERSION);
        } catch (java.io.IOException failure) {
            plugin.getLogger().log(Level.WARNING, "Не удалось записать templates/.bundle", failure);
        }
    }

    public boolean reload() {
        File[] files = directory.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) return false;
        Arrays.sort(files);
        Map<String, Template> loaded = new LinkedHashMap<>();
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - 4).toLowerCase(Locale.ROOT);
            try {
                loaded.put(id, new Template(id, YamlConfiguration.loadConfiguration(file)));
            } catch (RuntimeException failure) {
                plugin.getLogger().log(Level.WARNING, "Схема " + file.getName() + " не загружена", failure);
            }
        }
        templates = loaded;
        return true;
    }

    public List<Template> all() {
        return new ArrayList<>(templates.values());
    }

    public Template get(String id) {
        return id == null ? null : templates.get(id.toLowerCase(Locale.ROOT));
    }

    /** Saves the look of a seller (type, grid, decor, mode, pins) as a new template named {@code id}. */
    public boolean saveFrom(String id, String displayName, YamlConfiguration seller) {
        String clean = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        if (!clean.matches("[a-z0-9_-]{1,32}")) return false;
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("name", displayName);
        yaml.set("description", List.of("Ваша схема, сохранённая из верстака"));
        yaml.set("icon", seller.getString("icon.material", "PAPER"));
        yaml.set("type", seller.getString("type", "SHOP"));
        if (seller.contains("mode")) yaml.set("mode", seller.getString("mode"));
        SellerBook.copy(seller, "layout", yaml);
        SellerBook.copy(seller, "items", yaml);
        if (!AtomicYamlStore.save(yaml, new File(directory, clean + ".yml"), plugin.getLogger())) return false;
        reload();
        return true;
    }
}
