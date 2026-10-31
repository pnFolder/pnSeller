package ru.privatenull.pnseller.model;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One item the shop buys: what it is, how much it pays and which limits apply. */
public final class SellerProduct {

    public static final int NO_LIMIT = -1;

    private final String id;
    private ItemStack item;
    private double price = 1.0;
    private String currency = "vault";
    private MatchMode match = MatchMode.MATERIAL;
    private boolean enabled = true;
    private int dailyLimit = NO_LIMIT;
    private int serverLimit;
    private List<String> commands = new ArrayList<>();
    private String since = "";
    private String until = "";

    public SellerProduct(String id, ItemStack item) {
        this.id = id;
        setItem(item);
    }

    public String id() {
        return id;
    }

    /** Template stack with amount 1. */
    public ItemStack item() {
        return item.clone();
    }

    public void setItem(ItemStack source) {
        ItemStack copy = source.clone();
        copy.setAmount(1);
        this.item = copy;
    }

    public boolean matches(ItemStack candidate) {
        return match.matches(item, candidate);
    }

    public double price() {
        return price;
    }

    public void setPrice(double price) {
        this.price = Double.isFinite(price) ? Math.max(0.0, price) : 0.0;
    }

    public String currency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency == null || currency.isBlank() ? "vault" : currency.trim().toLowerCase(Locale.ROOT);
    }

    public MatchMode match() {
        return match;
    }

    public void setMatch(MatchMode match) {
        this.match = match == null ? MatchMode.MATERIAL : match;
    }

    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int dailyLimit() {
        return dailyLimit;
    }

    /** Items per day the whole server may sell of this product; 0 means no limit. */
    public int serverLimit() {
        return serverLimit;
    }

    public void setServerLimit(int serverLimit) {
        this.serverLimit = Math.max(0, serverLimit);
    }

    public boolean hasDailyLimit() {
        return dailyLimit > 0;
    }

    public void setDailyLimit(int dailyLimit) {
        this.dailyLimit = dailyLimit > 0 ? dailyLimit : NO_LIMIT;
    }

    /** First Minecraft version the product is offered on; empty for all. */
    public String since() {
        return since;
    }

    public void setSince(String since) {
        this.since = since == null ? "" : since.trim();
    }

    /** First Minecraft version the product is no longer offered on; empty for none. */
    public String until() {
        return until;
    }

    public void setUntil(String until) {
        this.until = until == null ? "" : until.trim();
    }

    public List<String> commands() {
        return commands;
    }

    public void setCommands(List<String> commands) {
        this.commands = commands == null ? new ArrayList<>() : new ArrayList<>(commands);
    }
}
