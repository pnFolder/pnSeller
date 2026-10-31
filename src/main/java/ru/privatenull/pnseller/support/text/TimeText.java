package ru.privatenull.pnseller.support.text;

/** Short Russian durations for menus: "2 ч 5 мин", "45 мин", "30 сек". */
public final class TimeText {

    private TimeText() {
    }

    public static String format(long millis) {
        long seconds = Math.max(0L, millis / 1000L);
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        if (hours > 0) return minutes > 0 ? hours + " ч " + minutes + " мин" : hours + " ч";
        if (minutes > 0) return minutes + " мин";
        return seconds + " сек";
    }
}
