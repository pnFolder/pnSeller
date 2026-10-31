package ru.privatenull.pnseller.support;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnseller.support.economy.MoneyFormat;
import ru.privatenull.pnseller.support.text.ColorUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextAndMoneyTest {

    @Test
    void digitsRightAfterAColourStayInTheText() {
        // "&#A7F3D0" followed by "10" used to be read as an 8-digit RGBA colour that swallowed the number.
        assertEquals("10", strip(ColorUtil.colorize("&#A7F3D010")));
        assertEquals("0 шт.", strip(ColorUtil.colorize("&#A7F3D00 шт.")));
        assertEquals("1234", strip(ColorUtil.colorize("&#A7F3D01234")));
        assertEquals("abcdef", strip(ColorUtil.colorize("&#A7F3D0abcdef")));
    }

    @Test
    void sixDigitColourStillWorks() {
        assertTrue(ColorUtil.colorize("&#5FD7FFРуды").contains("Руды"));
    }

    @Test
    void moneyUsesConfiguredSymbolTemplateAndSeparator() {
        assertEquals("1 234.5$", MoneyFormat.format("{amount}{symbol}", "$", 1234.5, " "));
        assertEquals("$1,000", MoneyFormat.format("{symbol}{amount}", "$", 1000.0, ","));
        assertEquals("15 поинтов", MoneyFormat.format("{amount} {symbol}", "поинтов", 15.0, ""));
        assertEquals("2.5", MoneyFormat.format(null, null, 2.5, ""));
    }

    private static String strip(String legacy) {
        return legacy.replaceAll("§x(?:§[0-9a-fA-F]){6}|§.", "");
    }
}
