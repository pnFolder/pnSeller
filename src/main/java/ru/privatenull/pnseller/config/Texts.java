package ru.privatenull.pnseller.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A YAML file with player-facing texts (messages.yml, gui.yml). Keys missing from the server's copy fall back to
 * the bundled file, so an old config keeps working after an update. Placeholders are passed as name/value pairs.
 */
public final class Texts {

    private final JavaPlugin plugin;
    private final String fileName;
    private volatile YamlConfiguration yaml = new YamlConfiguration();

    public Texts(JavaPlugin plugin, String fileName) {
        this.plugin = plugin;
        this.fileName = fileName;
    }

    public void reload() {
        File file = new File(plugin.getDataFolder(), fileName);
        if (!file.isFile()) plugin.saveResource(fileName, false);
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        try (InputStream stream = plugin.getResource(fileName)) {
            if (stream != null) {
                loaded.setDefaults(YamlConfiguration.loadConfiguration(
                        new InputStreamReader(stream, StandardCharsets.UTF_8)));
            }
        } catch (java.io.IOException ignored) {
            // The bundled defaults are a convenience; the server copy still works without them.
        }
        yaml = loaded;
    }

    public String raw(String path) {
        String value = yaml.getString(path);
        return value == null ? path : value;
    }

    public boolean has(String path) {
        return yaml.contains(path);
    }

    public int integer(String path, int fallback) {
        return yaml.getInt(path, fallback);
    }

    public boolean bool(String path, boolean fallback) {
        return yaml.getBoolean(path, fallback);
    }

    public double number(String path, double fallback) {
        return yaml.getDouble(path, fallback);
    }

    /** One coloured line with {@code {prefix}} and the given {@code name, value, ...} pairs substituted. */
    public String text(String path, String... vars) {
        return ColorUtil.colorize(fill(raw(path), vars));
    }

    /** A list of coloured lines; a single string value counts as a one-line list. */
    public List<String> lines(String path, String... vars) {
        List<String> source = yaml.isList(path) ? yaml.getStringList(path)
                : yaml.isString(path) ? List.of(yaml.getString(path, "")) : List.of();
        List<String> result = new ArrayList<>(source.size());
        for (String line : source) result.add(ColorUtil.colorize(fill(line, vars)));
        return result;
    }

    public String fill(String template, String... vars) {
        String result = template.replace("{prefix}", yaml.getString("prefix", ""));
        for (int i = 0; i + 1 < vars.length; i += 2) {
            result = result.replace("{" + vars[i] + "}", vars[i + 1] == null ? "" : vars[i + 1]);
        }
        return result;
    }
}
