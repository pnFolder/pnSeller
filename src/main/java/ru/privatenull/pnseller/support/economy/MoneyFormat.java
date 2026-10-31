package ru.privatenull.pnseller.support.economy;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Writes an amount with a configurable symbol, template and thousands separator. */
public final class MoneyFormat {

    private MoneyFormat() {
    }

    /**
     * @param template  for example {@code "{symbol}{amount}"} or {@code "{amount} {symbol}"}
     * @param symbol    currency sign, for example {@code "$"}
     * @param separator thousands separator; empty for none
     */
    public static String format(String template, String symbol, double amount, String separator) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        String sep = separator == null ? "" : separator;
        DecimalFormat format = new DecimalFormat(sep.isEmpty() ? "0.##" : "#,##0.##", symbols);
        String number = format.format(amount);
        if (!sep.isEmpty() && !sep.equals(",")) number = number.replace(",", sep);
        return (template == null ? "{amount}" : template)
                .replace("{amount}", number)
                .replace("{symbol}", symbol == null ? "" : symbol);
    }
}
