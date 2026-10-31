package ru.privatenull.pnseller.shop;

import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.privatenull.pnseller.model.SellerProduct;

/**
 * Where sold items come from: the player's inventory, or the slots of a deposit menu. A sale either takes
 * everything it announces or is rolled back with {@link #snapshot()} and {@link #restore(ItemStack[])}.
 */
public final class ItemSource {

    private final Inventory inventory;
    private final int[] slots;

    private ItemSource(Inventory inventory, int[] slots) {
        this.inventory = inventory;
        this.slots = slots;
    }

    /** The 36 storage slots of the player's inventory (hotbar and main part, no armour or off hand). */
    public static ItemSource ofPlayer(Player player) {
        int[] slots = new int[36];
        for (int i = 0; i < slots.length; i++) slots[i] = i;
        return new ItemSource(player.getInventory(), slots);
    }

    /** Only the given slots of an inventory, for example the deposit slots of a menu. */
    public static ItemSource ofSlots(Inventory inventory, int[] slots) {
        return new ItemSource(inventory, slots.clone());
    }

    public int count(SellerProduct product) {
        int total = 0;
        for (int slot : slots) {
            ItemStack stack = inventory.getItem(slot);
            if (product.matches(stack)) total += stack.getAmount();
        }
        return total;
    }

    /** Removes up to {@code amount} matching items and returns how many were removed. */
    public int take(SellerProduct product, int amount) {
        int left = amount;
        for (int slot : slots) {
            if (left <= 0) break;
            ItemStack stack = inventory.getItem(slot);
            if (!product.matches(stack)) continue;
            int removed = Math.min(left, stack.getAmount());
            if (removed >= stack.getAmount()) {
                inventory.setItem(slot, null);
            } else {
                ItemStack rest = stack.clone();
                rest.setAmount(stack.getAmount() - removed);
                inventory.setItem(slot, rest);
            }
            left -= removed;
        }
        return amount - left;
    }

    public ItemStack[] snapshot() {
        ItemStack[] copy = new ItemStack[slots.length];
        for (int i = 0; i < slots.length; i++) {
            ItemStack stack = inventory.getItem(slots[i]);
            copy[i] = stack == null ? null : stack.clone();
        }
        return copy;
    }

    public void restore(ItemStack[] snapshot) {
        for (int i = 0; i < slots.length && i < snapshot.length; i++) inventory.setItem(slots[i], snapshot[i]);
    }

    /** First enabled product among {@code products} that recognises the stack, or {@code null}. */
    public static SellerProduct find(Iterable<SellerProduct> products, ItemStack stack) {
        for (SellerProduct product : products) if (product.enabled() && product.matches(stack)) return product;
        return null;
    }
}
