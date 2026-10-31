package ru.privatenull.pnseller.shop;

/** The arithmetic of the price market: heavy selling pushes a price down, time lets it recover. */
public final class MarketMath {

    private MarketMath() {
    }

    /**
     * Price factor for an accumulated sales pressure: 1.0 with none, one half when the pressure equals the
     * sensitivity, never below {@code floor}.
     */
    public static double factor(double pressure, double sensitivity, double floor) {
        if (pressure <= 0.0 || sensitivity <= 0.0) return 1.0;
        double value = 1.0 / (1.0 + pressure / sensitivity);
        return Math.max(Math.min(1.0, floor), Math.min(1.0, value));
    }

    /** Pressure left after {@code elapsedMillis} of recovery at {@code perHour} items per hour. */
    public static double decayed(double pressure, long elapsedMillis, double perHour) {
        if (pressure <= 0.0 || elapsedMillis <= 0L) return Math.max(0.0, pressure);
        return Math.max(0.0, pressure - perHour * (elapsedMillis / 3_600_000.0));
    }

    /** Minutes until the pressure is gone, or 0 when it already is. */
    public static long minutesToRecover(double pressure, double perHour) {
        if (pressure <= 0.0 || perHour <= 0.0) return 0L;
        return (long) Math.ceil(pressure / perHour * 60.0);
    }
}
