package ru.privatenull.pnseller.integration;

import org.pnfolder.pnlibrary.api.placeholders.PlaceholderService;
import org.pnfolder.pnlibrary.api.placeholders.PlaceholderValue;
import org.pnfolder.pnlibrary.api.registry.Visibility;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Старые адреса %pnseller_*%, которые админы уже вписали в конфиги.
 * Это адреса без класса-группы (%pnseller_sold% = префикс + одно слово), поэтому через @Placeholders их не выразить:
 * группа всегда первое слово адреса, и получилось бы %pnseller_pnseller_sold%. Для таких имён библиотека даёт
 * {@link PlaceholderService#value}.
 */
final class SellerPlaceholders {
    static final String PREFIX = "pnseller";
    private static final String ZERO = "0";

    /** Имя в адресе, под которым раньше принималась валюта, и настоящая валюта в статистике. */
    private static final Map<String, String> CURRENCIES = new LinkedHashMap<>();

    static {
        CURRENCIES.put("vault", "vault");
        CURRENCIES.put("money", "vault");
        CURRENCIES.put("economy", "vault");
        CURRENCIES.put("playerpoints", "playerpoints");
        CURRENCIES.put("player-points", "playerpoints");
        CURRENCIES.put("points", "playerpoints");
        CURRENCIES.put("pp", "playerpoints");
    }

    private SellerPlaceholders() {
    }

    /** Регистрирует все адреса; закрыть все возвращённые ручки можно при остановке модуля. */
    static List<AutoCloseable> register(PlaceholderService service, RuntimeData data) {
        List<AutoCloseable> handles = new ArrayList<>();
        handles.add(add(service, "sold", "Проданных предметов",
                viewer -> String.valueOf(data.soldItems(viewer.getPlayerId()))));
        for (Map.Entry<String, String> currency : CURRENCIES.entrySet()) {
            handles.add(add(service, "earned." + currency.getKey(), "Заработано: " + currency.getKey(),
                    viewer -> data.earned(viewer.getPlayerId(), currency.getValue())));
        }
        handles.add(add(service, "categories", "Категорий", viewer -> String.valueOf(data.categoryCount())));
        handles.add(add(service, "products", "Товаров", viewer -> String.valueOf(data.productCount())));
        handles.add(add(service, "version", "Версия pnSeller", viewer -> data.version()));
        return handles;
    }

    /** Нет значения (игрока нет, сбой данных) - показываем «0», как раньше fallback("0"). Версия без значения остаётся пустой. */
    private static AutoCloseable add(PlaceholderService service, String address, String description, PlaceholderValue value) {
        PlaceholderValue guarded = viewer -> {
            Object result;
            try {
                result = value.get(viewer);
            } catch (RuntimeException failure) {
                result = null;
            }
            return result == null && !address.equals("version") ? ZERO : result;
        };
        return service.value(address, description, PREFIX, Visibility.ALL, guarded);
    }
}
