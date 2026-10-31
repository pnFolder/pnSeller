package ru.privatenull.pnseller.seller;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.support.item.ItemFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * One kind of buyer defined in {@code sellers/<id>.yml}: how it works (type), how its menu is laid out and which
 * categories it buys. A server can have any number of them, each with its own command, permission and look.
 */
public final class Seller {

    /** What the product slots of a shop show. */
    public enum Shelf {
        /** The products of the open tab, page after page. */
        AUTO,
        /** Products pinned to slots by the admin. */
        MANUAL,
        /** Only the products that are in demand right now, from every category. */
        HOT,
        /** Only the products the player carries, best payout first. */
        INVENTORY,
        /** Every product, the ones that pay best right now (market and demand) first. */
        MARKET;

        public static Shelf parse(String value) {
            if (value == null) return AUTO;
            try {
                return valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return AUTO;
            }
        }
    }

    /** A decorative or custom-action slot character from the {@code items} section. */
    public record Decor(ItemStack item, List<String> commands, boolean close, String openSeller) {
    }

    private final String id;
    private final SellerType type;
    private final String title;
    private final String permission;
    private final boolean enabled;
    private final List<String> categories;
    private final List<String> commands;
    private final List<String> links;
    private final Layout layout;
    private final Map<Character, Decor> decor;
    private final char emptyFill;
    private final ItemStack icon;
    private final String iconName;
    private final List<String> iconLore;
    private final Shelf shelf;
    private final Map<Integer, String> pins;
    private final double budget;
    private final String budgetCurrency;

    public Seller(String id, SellerType type, String title, String permission, boolean enabled,
                  List<String> categories, List<String> commands, List<String> links, Layout layout,
                  Map<Character, Decor> decor, char emptyFill, ItemStack icon, String iconName, List<String> iconLore,
                  Shelf shelf, Map<Integer, String> pins, double budget, String budgetCurrency) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.permission = permission;
        this.enabled = enabled;
        this.categories = List.copyOf(categories);
        this.commands = List.copyOf(commands);
        this.links = List.copyOf(links);
        this.layout = layout;
        this.decor = Map.copyOf(decor);
        this.emptyFill = emptyFill;
        this.icon = icon;
        this.iconName = iconName;
        this.iconLore = List.copyOf(iconLore);
        this.shelf = shelf;
        this.pins = Map.copyOf(pins);
        this.budget = Math.max(0.0, budget);
        this.budgetCurrency = budgetCurrency;
    }

    public static Seller read(String id, ConfigurationSection yaml) {
        SellerType type = SellerType.parse(yaml.getString("type"));
        Layout layout = Layout.parse(yaml.getStringList("layout.pattern"));
        if (layout == null) layout = type.defaultLayout();
        Map<Character, Decor> decor = new HashMap<>();
        ConfigurationSection items = yaml.getConfigurationSection("items");
        if (items != null) {
            for (String key : items.getKeys(false)) {
                ConfigurationSection section = items.getConfigurationSection(key);
                if (key.length() != 1 || section == null) continue;
                ItemStack item = ItemFactory.fromSection(section);
                if (!ItemFactory.isRealItem(item)) continue;
                decor.put(key.charAt(0), new Decor(item, section.getStringList("commands"),
                        section.getBoolean("close", false), section.getString("open-seller", "")));
            }
        }
        String fill = yaml.getString("layout.empty-fill", "");
        ConfigurationSection iconSection = yaml.getConfigurationSection("icon");
        ItemStack icon = iconSection == null ? null : ItemFactory.fromSection(iconSection);
        if (!ItemFactory.isRealItem(icon)) icon = new ItemStack(Material.CHEST);
        Map<Integer, String> pins = new HashMap<>();
        ConfigurationSection pinSection = yaml.getConfigurationSection("pins");
        if (pinSection != null) {
            for (String key : pinSection.getKeys(false)) {
                String value = pinSection.getString(key, "");
                try {
                    int slot = Integer.parseInt(key);
                    if (slot >= 0 && slot < layout.size() && value.contains("/")) pins.put(slot, value);
                } catch (NumberFormatException ignored) {
                    // not a slot number
                }
            }
        }
        Shelf shelf = Shelf.parse(yaml.getString("mode"));
        return new Seller(id, type, yaml.getString("title", "&0Скупщик"), yaml.getString("permission", ""),
                yaml.getBoolean("enabled", true), yaml.getStringList("categories"),
                lower(yaml.getStringList("commands")), yaml.getStringList("sellers"), layout, decor,
                fill.isEmpty() ? Layout.EMPTY : fill.charAt(0), icon,
                yaml.getString("icon.name", yaml.getString("title", id)), yaml.getStringList("icon.lore"),
                shelf, pins, yaml.getDouble("budget.daily", 0.0), yaml.getString("budget.currency", "vault"));
    }

    private static List<String> lower(List<String> values) {
        List<String> result = new ArrayList<>(values.size());
        for (String value : values) result.add(value.toLowerCase(Locale.ROOT).replace("/", "").trim());
        return result;
    }

    public String id() {
        return id;
    }

    public SellerType type() {
        return type;
    }

    public String title() {
        return title;
    }

    /** Permission needed to open it; empty means everybody (pnseller.use still applies). */
    public String permission() {
        return permission;
    }

    public boolean enabled() {
        return enabled;
    }

    /** Category ids this seller buys; empty means every category the player can see. */
    public List<String> categories() {
        return categories;
    }

    /** Extra commands that open this seller, written without the slash. */
    public List<String> commands() {
        return commands;
    }

    /** For hub menus: ids of the sellers shown as buttons. Empty means every other seller. */
    public List<String> links() {
        return links;
    }

    public Layout layout() {
        return layout;
    }

    public java.util.Set<Character> decorKeys() {
        return decor.keySet();
    }

    public Decor decor(char key) {
        return decor.get(key);
    }

    /** Decor character used for unused tab, arrow and button slots; {@link Layout#EMPTY} when none. */
    public char emptyFill() {
        return emptyFill;
    }

    /** Showcase mode: products stand in the slots the admin pinned them to instead of flowing through pages. */
    public boolean manual() {
        return shelf == Shelf.MANUAL;
    }

    /** Money this seller may pay out per day to the whole server together; 0 means no budget. */
    public double budget() {
        return budget;
    }

    /** The currency the budget is counted in; products paid in another currency do not use it up. */
    public String budgetCurrency() {
        return budgetCurrency;
    }

    public Shelf shelf() {
        return shelf;
    }

    /** Slot to {@code category/product} for a showcase seller. */
    public Map<Integer, String> pins() {
        return pins;
    }

    public ItemStack icon() {
        return icon.clone();
    }

    public String iconName() {
        return iconName;
    }

    public List<String> iconLore() {
        return iconLore;
    }
}
