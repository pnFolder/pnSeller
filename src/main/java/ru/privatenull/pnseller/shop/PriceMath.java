package ru.privatenull.pnseller.shop;

import java.util.Map;
import java.util.function.Predicate;

/** Payout arithmetic kept free of Bukkit types so it can be tested directly. */
public final class PriceMath {

    private PriceMath() {
    }

    /** {@code price * amount * multiplier}, rounded to cents, or rounded down to whole units for integer currencies. */
    public static double total(double price, int amount, double multiplier, boolean wholeUnits) {
        double raw = price * amount * multiplier;
        if (!Double.isFinite(raw) || raw <= 0.0) return 0.0;
        if (wholeUnits) return Math.floor(raw + 1e-9);
        return Math.round(raw * 100.0) / 100.0;
    }

    /** The largest multiplier whose permission the player holds; 1.0 when none applies. */
    public static double bestMultiplier(Map<String, Double> byPermission, Predicate<String> has) {
        double best = 1.0;
        for (Map.Entry<String, Double> entry : byPermission.entrySet()) {
            if (entry.getValue() > best && has.test(entry.getKey())) best = entry.getValue();
        }
        return best;
    }

    /** How many items may still be sold today under {@code limit}; {@link Integer#MAX_VALUE} when unlimited. */
    public static int remaining(int limit, int soldToday) {
        if (limit <= 0) return Integer.MAX_VALUE;
        return Math.max(0, limit - soldToday);
    }
}
