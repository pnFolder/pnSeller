package ru.privatenull.pnseller.model;

import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.Permissible;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** A tab of the shop: an icon plus an ordered list of products. */
public final class SellerCategory {

    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,32}");

    private final String id;
    private String displayName;
    private ItemStack icon;
    private List<String> lore = new ArrayList<>();
    private boolean enabled = true;
    private String permission = "";
    private int minLevel;
    private int order;
    private final Map<String, SellerProduct> products = new LinkedHashMap<>();

    public SellerCategory(String id, String displayName, ItemStack icon) {
        this.id = id;
        this.displayName = displayName;
        this.icon = icon;
    }

    public static boolean isValidId(String value) {
        return value != null && ID.matcher(value).matches();
    }

    public static String normalizeId(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public ItemStack icon() {
        return icon.clone();
    }

    public void setIcon(ItemStack source) {
        ItemStack copy = source.clone();
        copy.setAmount(1);
        this.icon = copy;
    }

    public List<String> lore() {
        return lore;
    }

    public void setLore(List<String> lore) {
        this.lore = lore == null ? new ArrayList<>() : new ArrayList<>(lore);
    }

    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** Permission needed to see the category; empty means everybody. */
    public String permission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = permission == null ? "" : permission.trim();
    }

    /** Buyer level (1 is the first) a player needs before this category opens; 0 means no requirement. */
    public int minLevel() {
        return minLevel;
    }

    public void setMinLevel(int minLevel) {
        this.minLevel = Math.max(0, minLevel);
    }

    public int order() {
        return order;
    }

    public void setOrder(int order) {
        this.order = order;
    }

    public List<SellerProduct> products() {
        return Collections.unmodifiableList(new ArrayList<>(products.values()));
    }

    public SellerProduct product(String productId) {
        return productId == null ? null : products.get(productId);
    }

    public void add(SellerProduct product) {
        products.put(product.id(), product);
    }

    public boolean remove(String productId) {
        return products.remove(productId) != null;
    }

    /** Moves a product by {@code delta} positions; returns whether the order changed. */
    public boolean move(String productId, int delta) {
        List<SellerProduct> list = new ArrayList<>(products.values());
        int from = -1;
        for (int i = 0; i < list.size(); i++) if (list.get(i).id().equals(productId)) from = i;
        int to = from + delta;
        if (from < 0 || to < 0 || to >= list.size() || from == to) return false;
        list.add(to, list.remove(from));
        products.clear();
        for (SellerProduct product : list) products.put(product.id(), product);
        return true;
    }

    /** A product id derived from {@code base} that is not used yet in this category. */
    public String freeProductId(String base) {
        String root = base.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
        if (root.length() > 40) root = root.substring(0, 40);
        String candidate = root;
        for (int suffix = 2; products.containsKey(candidate); suffix++) candidate = root + "_" + suffix;
        return candidate;
    }

    public boolean visibleTo(Permissible who) {
        return enabled && (permission.isEmpty() || who.hasPermission(permission));
    }
}
