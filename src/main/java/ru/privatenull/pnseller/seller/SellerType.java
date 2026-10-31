package ru.privatenull.pnseller.seller;

import java.util.List;
import java.util.Locale;

/** How a seller's menu works. */
public enum SellerType {
    /** Tabs and a product list; the player clicks a product to sell it from the inventory. */
    SHOP(List.of(
            "[TTTTTTT]",
            "PPPPPPPPP",
            "PPPPPPPPP",
            "PPPPPPPPP",
            "PPPPPPPPP",
            "<ES#I#A#>")),
    /** The player puts items into the menu and presses a button; unsold items come back when it closes. */
    DEPOSIT(List.of(
            "DDDDDDDDD",
            "DDDDDDDDD",
            "DDDDDDDDD",
            "DDDDDDDDD",
            "#########",
            "X###C###I")),
    /** A menu of buttons that open other sellers. */
    HUB(List.of(
            "#########",
            "#NNNNNNN#",
            "#########",
            "####X####"));

    private final List<String> defaultPattern;

    SellerType(List<String> defaultPattern) {
        this.defaultPattern = defaultPattern;
    }

    public Layout defaultLayout() {
        return Layout.parse(defaultPattern);
    }

    public static SellerType parse(String value) {
        if (value == null) return SHOP;
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return SHOP;
        }
    }
}
