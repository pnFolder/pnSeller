package ru.privatenull.pnseller.seller;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;

/** A ready-made schematic from {@code templates/*.yml}: type, grid, decor and a short description for the gallery. */
public final class Template {

    private final String id;
    private final YamlConfiguration yaml;

    public Template(String id, YamlConfiguration yaml) {
        this.id = id;
        this.yaml = yaml;
    }

    public String id() {
        return id;
    }

    public String name() {
        return yaml.getString("name", id);
    }

    public List<String> description() {
        return yaml.getStringList("description");
    }

    /** One sentence: what the player does in a menu made from this schematic. */
    public String play() {
        return yaml.getString("play", "");
    }

    public Material icon() {
        Material material = Material.matchMaterial(yaml.getString("icon", "PAPER"));
        return material == null ? Material.PAPER : material;
    }

    public SellerType type() {
        return SellerType.parse(yaml.getString("type"));
    }

    public boolean manual() {
        return mode() == Seller.Shelf.MANUAL;
    }

    public Seller.Shelf mode() {
        return Seller.Shelf.parse(yaml.getString("mode"));
    }

    public Layout layout() {
        Layout layout = Layout.parse(yaml.getStringList("layout.pattern"));
        return layout == null ? type().defaultLayout() : layout;
    }

    /** The parts of the template that end up in a seller file. */
    public ConfigurationSection source() {
        return yaml;
    }
}
