package ru.privatenull.pnseller.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/** Marks an inventory as a pnSeller menu and remembers what each slot does, so one listener serves every screen. */
public final class SellerHolder implements InventoryHolder {

    @FunctionalInterface
    public interface Action {
        void run(Player player, ClickType click);
    }

    /** A click on a slot where the player may also hold an item on the cursor (deposit slots). */
    @FunctionalInterface
    public interface CursorAction {
        void run(Player player, int slot, ClickType click, ItemStack cursor);
    }

    /** A click on an item in the player's own inventory while the menu is open. */
    @FunctionalInterface
    public interface BottomAction {
        void run(Player player, int slot, ClickType click, ItemStack item);
    }

    public enum Kind { SHOP, EDITOR, DEPOSIT, HUB }

    private final Kind kind;
    private final Map<Integer, Action> actions = new HashMap<>();
    private final Map<Integer, CursorAction> cursorActions = new HashMap<>();
    private Inventory inventory;
    private BiConsumer<Player, ItemStack> bottomClick;
    private BottomAction bottomAction;
    private Runnable closeHandler;

    /** Screen state; each screen uses the fields it needs. */
    public String sellerId;
    public String categoryId;
    public String productId;
    public int page;
    public int categoryPage;
    /** Fingerprint of what the shop screen showed when it was last drawn; see ShopMenu#refreshOpen. */
    public long signature;
    /** Seller editor: the character a layout cell is painted with. */
    public char brush = '#';

    public SellerHolder(Kind kind) {
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public void bind(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** Empties the inventory and forgets all actions before a screen draws itself again. */
    public void clear() {
        clearExcept(Set.of());
    }

    /** Like {@link #clear()}, but leaves the items in {@code keep} (the slots a player fills by hand). */
    public void clearExcept(Set<Integer> keep) {
        actions.clear();
        cursorActions.clear();
        bottomClick = null;
        bottomAction = null;
        if (inventory == null) return;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (!keep.contains(slot)) inventory.setItem(slot, null);
        }
    }

    public void set(int slot, ItemStack item) {
        if (slot < 0 || slot >= inventory.getSize()) return;
        inventory.setItem(slot, item);
        actions.remove(slot);
        cursorActions.remove(slot);
    }

    public void set(int slot, ItemStack item, Action action) {
        set(slot, item);
        if (action != null) actions.put(slot, action);
    }

    public void onCursorClick(int slot, CursorAction action) {
        cursorActions.put(slot, action);
    }

    public CursorAction cursorAction(int slot) {
        return cursorActions.get(slot);
    }

    public Action action(int slot) {
        return actions.get(slot);
    }

    /** Called when the player clicks an item in their own inventory while this menu is open. */
    public void onBottomClick(BiConsumer<Player, ItemStack> handler) {
        this.bottomClick = handler;
    }

    public BiConsumer<Player, ItemStack> bottomClick() {
        return bottomClick;
    }

    /** Same as {@link #onBottomClick(BiConsumer)} but also reports the slot and click type; takes precedence. */
    public void onBottomAction(BottomAction handler) {
        this.bottomAction = handler;
    }

    public BottomAction bottomAction() {
        return bottomAction;
    }

    /** Runs when the player closes the menu, for example to hand deposited items back. */
    public void onClose(Runnable handler) {
        this.closeHandler = handler;
    }

    public Runnable closeHandler() {
        return closeHandler;
    }

    public void fillEmpty(ItemStack filler, int from, int to) {
        for (int slot = from; slot <= to; slot++) {
            if (inventory.getItem(slot) == null) inventory.setItem(slot, filler);
        }
    }
}
