package ru.privatenull.pnseller.catalog;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import ru.privatenull.pnseller.support.ServerVersion;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Knows in which Minecraft version every item appeared. The only thing it asks the server is its version, so a
 * single set of category files works from 1.16.5 up to the newest release: items the server does not have yet are
 * skipped instead of turning into stone.
 */
public final class ItemCatalog {

    private final ServerVersion server;
    private final Predicate<String> existsOnServer;
    private final Map<String, ServerVersion> since = new HashMap<>();

    /** Catalog for the running server; materials are checked against the server's own Material list. */
    public static ItemCatalog forServer(ServerVersion server) {
        ItemCatalog catalog = new ItemCatalog(server, name -> Material.matchMaterial(name) != null);
        try (InputStream stream = ItemCatalog.class.getResourceAsStream("/catalog/materials.yml")) {
            if (stream != null) {
                catalog.load(YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8)));
            }
        } catch (java.io.IOException ignored) {
            // Without the table only the server's own Material list gates items.
        }
        return catalog;
    }

    public ItemCatalog(ServerVersion server, Predicate<String> existsOnServer) {
        this.server = server;
        this.existsOnServer = existsOnServer;
    }

    /** Reads the {@code since} list of materials.yml. */
    public void load(ConfigurationSection yaml) {
        for (Map<?, ?> entry : yaml.getMapList("since")) {
            ServerVersion version = ServerVersion.parse(String.valueOf(entry.get("version")));
            Object materials = entry.get("materials");
            if (!(materials instanceof List<?> list)) continue;
            for (Object material : list) since.put(String.valueOf(material).toUpperCase(Locale.ROOT), version);
        }
    }

    public ServerVersion server() {
        return server;
    }

    /** First version the material is known in; 1.16.5 for everything the table does not list. */
    public ServerVersion since(String material) {
        ServerVersion version = since.get(normalize(material));
        return version == null ? new ServerVersion(1, 16, 5) : version;
    }

    public int knownCount() {
        return since.size();
    }

    /** Whether the material can exist on this server: old enough in the table and present in its Material list. */
    public boolean available(String material) {
        String name = normalize(material);
        if (name.isEmpty()) return false;
        if (server.isKnown() && server.compareTo(since(name)) < 0) return false;
        return existsOnServer.test(name);
    }

    /**
     * Whether a product written for the versions {@code [from, until)} can be used here.
     * Blank bounds are open; an unreadable bound is ignored.
     */
    public boolean inRange(String from, String until) {
        if (!server.isKnown()) return true;
        if (from != null && !from.isBlank()) {
            ServerVersion min = ServerVersion.parse(from);
            if (min.isKnown() && server.compareTo(min) < 0) return false;
        }
        if (until != null && !until.isBlank()) {
            ServerVersion max = ServerVersion.parse(until);
            if (max.isKnown() && server.compareTo(max) >= 0) return false;
        }
        return true;
    }

    private static String normalize(String material) {
        return material == null ? "" : material.trim().toUpperCase(Locale.ROOT);
    }
}
