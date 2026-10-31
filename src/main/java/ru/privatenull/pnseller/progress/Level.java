package ru.privatenull.pnseller.progress;

import java.util.Comparator;
import java.util.List;

/** A buyer level: reached after selling {@code sold} items in total, pays {@code multiplier} times more. */
public record Level(String name, long sold, double multiplier) {

    /** The highest level whose threshold {@code sold} has reached; the first level when the list starts above it. */
    public static Level of(List<Level> levels, long sold) {
        Level best = levels.get(0);
        for (Level level : levels) if (level.sold() <= sold && level.sold() >= best.sold()) best = level;
        return best;
    }

    /** The level after {@code current}, or {@code null} at the top. */
    public static Level next(List<Level> levels, Level current) {
        Level next = null;
        for (Level level : levels) {
            if (level.sold() > current.sold() && (next == null || level.sold() < next.sold())) next = level;
        }
        return next;
    }

    public static Comparator<Level> byThreshold() {
        return Comparator.comparingLong(Level::sold);
    }
}
