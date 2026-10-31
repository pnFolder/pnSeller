package ru.privatenull.pnseller.stats;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** What one player has sold: lifetime totals plus the counters of the current day. */
public final class PlayerStats {

    private String name = "";
    private long soldItems;
    private final Map<String, Double> earned = new LinkedHashMap<>();
    private String day = "";
    private final Map<String, Integer> soldToday = new HashMap<>();
    private final Map<String, Double> earnedToday = new HashMap<>();
    private final Set<String> claimedToday = new HashSet<>();
    private double boosterMultiplier = 1.0;
    private long boosterUntil;
    private boolean autoSell;

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public long soldItems() {
        return soldItems;
    }

    public void setSoldItems(long soldItems) {
        this.soldItems = Math.max(0L, soldItems);
    }

    public Map<String, Double> earned() {
        return earned;
    }

    public double earned(String currency) {
        return earned.getOrDefault(currency, 0.0);
    }

    public boolean boosterActive(long now) {
        return boosterMultiplier > 1.0 && boosterUntil > now;
    }

    public double boosterMultiplier() {
        return boosterMultiplier;
    }

    public long boosterUntil() {
        return boosterUntil;
    }

    public void setBooster(double multiplier, long untilMillis) {
        this.boosterMultiplier = Math.max(1.0, multiplier);
        this.boosterUntil = untilMillis;
    }

    public void clearBooster() {
        this.boosterMultiplier = 1.0;
        this.boosterUntil = 0L;
    }

    public boolean autoSell() {
        return autoSell;
    }

    public void setAutoSell(boolean autoSell) {
        this.autoSell = autoSell;
    }

    public String day() {
        return day;
    }

    public Map<String, Integer> todayCounters() {
        return soldToday;
    }

    public Map<String, Double> todayEarned() {
        return earnedToday;
    }

    /** Ids of the orders this player has already been paid for today. */
    public Set<String> todayClaimed() {
        return claimedToday;
    }

    public void restoreDay(String day, Map<String, Integer> counters) {
        this.day = day == null ? "" : day;
        soldToday.clear();
        earnedToday.clear();
        claimedToday.clear();
        if (counters != null) soldToday.putAll(counters);
    }

    /** Forgets yesterday's counters once the date changes. */
    public void rollDay(LocalDate today) {
        String key = today.toString();
        if (!key.equals(day)) {
            day = key;
            soldToday.clear();
            earnedToday.clear();
            claimedToday.clear();
        }
    }

    public int soldToday(String productKey, LocalDate today) {
        rollDay(today);
        return soldToday.getOrDefault(productKey, 0);
    }

    public void record(String productKey, String currency, int amount, double total, LocalDate today) {
        rollDay(today);
        soldItems += amount;
        soldToday.merge(productKey, amount, Integer::sum);
        earnedToday.merge(productKey, total, Double::sum);
        earned.merge(currency, total, Double::sum);
    }

    public double earnedToday(String productKey, LocalDate today) {
        rollDay(today);
        return earnedToday.getOrDefault(productKey, 0.0);
    }

    public boolean claimed(String orderId, LocalDate today) {
        rollDay(today);
        return claimedToday.contains(orderId);
    }
}
