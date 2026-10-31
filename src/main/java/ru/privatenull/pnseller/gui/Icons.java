package ru.privatenull.pnseller.gui;

import com.google.common.collect.ImmutableMultimap;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.privatenull.pnseller.support.BukkitCompat;
import ru.privatenull.pnseller.support.text.ColorUtil;

import java.util.ArrayList;
import java.util.List;

/** Small helpers that build the menu items; all texts go through {@link ColorUtil}. */
public final class Icons {

    public static final String ACCENT = "&#5FD7FF";
    public static final String TEXT = "&#C2CBD3";
    public static final String DIM = "&#69747E";
    public static final String VALUE = "&#A7F3D0";
    public static final String WARN = "&#FFB347";
    public static final String BAD = "&#FF8A8A";

    private static volatile boolean texturedHeads = true;

    private Icons() {
    }

    /** Textured heads look broken on some clients and servers, so they are opt-in ({@code gui.textured-heads}). */
    public static void setTexturedHeads(boolean enabled) {
        texturedHeads = enabled;
    }

    public static ItemStack item(Material material, String name, List<String> lore) {
        return decorate(new ItemStack(material), name, lore);
    }

    public static ItemStack item(Material material, String name, String... lore) {
        return item(material, name, List.of(lore));
    }

    public static ItemStack head(String texture, String name, List<String> lore) {
        return head(texture, name, lore.toArray(String[]::new));
    }

    public static ItemStack head(String texture, String name, String... lore) {
        if (!texturedHeads) return item(SellerDesign.materialFor(texture), name, List.of(lore));
        return decorate(SellerDesign.head(texture, ColorUtil.colorize(name)), name, List.of(lore));
    }

    /** Replaces name and lore of {@code base}, and hides the vanilla attribute tooltip. */
    public static ItemStack decorate(ItemStack base, String name, List<String> lore) {
        ItemStack item = base.clone();
        item.setAmount(1);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        if (name != null) meta.setDisplayName(ColorUtil.colorize(name));
        meta.setLore(colorize(lore));
        hideAttributes(meta);
        item.setItemMeta(meta);
        return item;
    }

    /** Keeps the item's own name and lore and appends {@code extra}; used for products that show a real item. */
    public static ItemStack withExtraLore(ItemStack base, List<String> extra) {
        ItemStack item = base.clone();
        item.setAmount(1);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        List<String> lore = new ArrayList<>();
        if (meta.hasLore() && meta.getLore() != null) lore.addAll(meta.getLore());
        lore.addAll(extra);
        meta.setLore(lore);
        hideAttributes(meta);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack glow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        item.addUnsafeEnchantment(BukkitCompat.EnchantmentCompat.unbreaking(), 1);
        return item;
    }

    public static ItemStack filler(Material material) {
        return item(material, " ");
    }

    public static List<String> colorize(List<String> lines) {
        List<String> result = new ArrayList<>(lines.size());
        for (String line : lines) result.add(ColorUtil.colorize(line));
        return result;
    }

    /** "Label" with its value on the next line, the layout used across all menus. */
    public static List<String> row(String label, String value) {
        return List.of(" " + TEXT + label, " " + DIM + "↳ " + VALUE + value);
    }

    /** A click hint; every kind of click has its own colour, as in the Machine screens of pnCases. */
    public static String click(String button, String action) {
        String color = switch (button.toLowerCase(java.util.Locale.ROOT)) {
            case "лкм" -> WARN;
            case "пкм" -> BAD;
            case "shift + лкм" -> "&#65D1FC";
            case "shift + пкм" -> "&#C79BFF";
            case "колёсико" -> "&#F6E58D";
            case "предмет" -> VALUE;
            default -> "&#C2CBD3";
        };
        return " " + color + "[" + button + "] &f" + action;
    }

    public static void hideAttributes(ItemMeta meta) {
        if (meta == null) return;
        meta.setAttributeModifiers(ImmutableMultimap.of());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        try {
            meta.addItemFlags(ItemFlag.valueOf("HIDE_ADDITIONAL_TOOLTIP"));
        } catch (IllegalArgumentException ignored) {
            // The flag does not exist before Minecraft 1.20.5.
        }
    }
}
