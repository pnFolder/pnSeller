package ru.privatenull.pnseller.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;

/** Fired before items are taken from a player and paid for. Cancel it to stop the sale or change the payout. */
public final class SellerSellEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final SellerCategory category;
    private final SellerProduct product;
    private final int amount;
    private double total;
    private boolean cancelled;

    public SellerSellEvent(Player player, SellerCategory category, SellerProduct product, int amount, double total) {
        this.player = player;
        this.category = category;
        this.product = product;
        this.amount = amount;
        this.total = total;
    }

    public Player getPlayer() {
        return player;
    }

    public SellerCategory getCategory() {
        return category;
    }

    public SellerProduct getProduct() {
        return product;
    }

    public int getAmount() {
        return amount;
    }

    /** What the player will receive, in the product's currency, multipliers already applied. */
    public double getTotal() {
        return total;
    }

    public void setTotal(double total) {
        this.total = Double.isFinite(total) ? Math.max(0.0, total) : 0.0;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
