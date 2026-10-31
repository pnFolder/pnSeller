package ru.privatenull.pnseller.gui.editor;

import ru.privatenull.pnseller.PnSellerPlugin;
import ru.privatenull.pnseller.model.SellerCategory;
import ru.privatenull.pnseller.model.SellerProduct;
import ru.privatenull.pnseller.seller.Layout;
import ru.privatenull.pnseller.seller.Seller;

import java.util.ArrayList;
import java.util.List;

/** Finds what stops a seller from working: a menu without tabs or sell button, missing categories, dead currencies. */
final class SellerCheck {

    enum Severity { ERROR, WARNING }

    record Issue(Severity severity, String text) {
    }

    private SellerCheck() {
    }

    static List<Issue> evaluate(PnSellerPlugin plugin, Seller seller) {
        List<Issue> issues = new ArrayList<>();
        Layout layout = seller.layout();
        switch (seller.type()) {
            case SHOP -> {
                if (seller.shelf() == Seller.Shelf.AUTO && !layout.has(Layout.TAB)) issues.add(error("В схеме нет ни одной вкладки категории"));
                if (!seller.manual() && !layout.has(Layout.PRODUCT)) issues.add(error("В схеме нет слотов для товаров"));
                if (seller.manual() && !layout.has(Layout.PRODUCT)) issues.add(error("Для витрины нужны слоты товара в схеме"));
                if (seller.manual() && seller.pins().isEmpty()) issues.add(warning("На витрине ничего не закреплено"));
                if (!layout.has(Layout.CLOSE)) issues.add(warning("Нет кнопки «закрыть», меню закроется только по Esc"));
                categoryIssues(plugin, seller, issues);
            }
            case DEPOSIT -> {
                if (!layout.has(Layout.DEPOSIT)) issues.add(error("В схеме нет слотов для предметов"));
                if (!layout.has(Layout.CONFIRM)) issues.add(error("В схеме нет кнопки продажи"));
                categoryIssues(plugin, seller, issues);
            }
            case HUB -> {
                if (!layout.has(Layout.LINK)) issues.add(error("В схеме нет кнопок скупщиков"));
                if (plugin.getSellers().linked(seller).isEmpty()) issues.add(warning("В хабе нечего показывать: нет других включённых скупщиков"));
            }
        }
        return issues;
    }

    private static void categoryIssues(PnSellerPlugin plugin, Seller seller, List<Issue> issues) {
        if (plugin.getRegistry().all().isEmpty()) {
            issues.add(error("На сервере нет ни одной категории"));
            return;
        }
        for (String id : seller.categories()) {
            if (plugin.getRegistry().category(id) == null) issues.add(warning("Категории «" + id + "» нет, она будет пропущена"));
        }
        boolean anyProduct = false;
        for (SellerCategory category : plugin.getRegistry().all()) {
            if (!seller.categories().isEmpty() && !seller.categories().contains(category.id())) continue;
            for (SellerProduct product : category.products()) {
                anyProduct |= product.enabled();
                if (!plugin.getEconomies().find(product.currency()).available()) {
                    issues.add(warning("Валюта «" + product.currency() + "» (товар " + category.id() + "/" + product.id() + ") недоступна"));
                    return;
                }
            }
        }
        if (!anyProduct) issues.add(error("Скупщику нечего покупать: нет включённых товаров"));
    }

    private static Issue error(String text) {
        return new Issue(Severity.ERROR, text);
    }

    private static Issue warning(String text) {
        return new Issue(Severity.WARNING, text);
    }

    static String describe(Issue issue) {
        return issue.severity() == Severity.ERROR ? "&#FC7165✖ " + issue.text() : "&#FCA865⚠ " + issue.text();
    }

}
