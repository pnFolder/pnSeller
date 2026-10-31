package ru.privatenull.pnseller.model;

import org.bukkit.inventory.ItemStack;

import java.util.Locale;

/** How a product recognises the items a player wants to sell. */
public enum MatchMode {
    /** Any item of the same material, whatever its name, lore or enchantments. */
    MATERIAL,
    /** Only items identical to the product template (name, lore, enchantments, NBT). */
    EXACT;

    public boolean matches(ItemStack template, ItemStack candidate) {
        if (template == null || candidate == null || candidate.getType().isAir() || candidate.getAmount() <= 0) {
            return false;
        }
        return this == MATERIAL ? template.getType() == candidate.getType() : template.isSimilar(candidate);
    }

    public MatchMode next() {
        return this == MATERIAL ? EXACT : MATERIAL;
    }

    public static MatchMode parse(String value) {
        if (value == null) return MATERIAL;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return MATERIAL;
        }
    }
}
