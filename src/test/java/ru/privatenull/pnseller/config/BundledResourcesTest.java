package ru.privatenull.pnseller.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bundled YAML files must parse and contain every key the code reads. */
class BundledResourcesTest {

    private static YamlConfiguration load(String name) throws Exception {
        try (InputStream stream = BundledResourcesTest.class.getResourceAsStream("/" + name)) {
            assertNotNull(stream, name + " is missing from the jar");
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
    }

    @Test
    void messagesContainEveryKeyTheCodeUses() throws Exception {
        YamlConfiguration messages = load("messages.yml");
        for (String key : List.of("prefix", "no-permission", "only-player", "player-not-found",
                "no-categories", "sold", "sold-many", "nothing-to-sell", "product-disabled", "category-no-permission",
                "currency-unavailable", "limit-reached", "quest-done", "quest-unlocked", "server-limit-reached", "budget-empty", "payout-too-small", "sale-cancelled", "sale-failed",
                "reloaded", "reload-failed", "prompt", "prompt-cancel",
                "prompt-cancelled", "editor-line", "sold-line", "sold-more", "sold-actionbar", "deposit-rejected",
                "deposit-full", "seller-not-found", "seller-no-permission", "hand-empty", "hand-not-sellable",
                "auto-on", "auto-off", "auto-sold",  
                "booster-given", "booster-received", "booster-global", "booster-cleared")) {
            assertTrue(messages.contains(key), "messages.yml lacks " + key);
        }
    }

    @Test
    void guiContainsEveryKeyTheCodeUses() throws Exception {
        YamlConfiguration gui = load("gui.yml");
        for (String key : List.of("shop.title", "shop.filler", "shop.all-word",
                "shop.category.lore", "shop.category.selected-lore",
                "shop.product.lore", "shop.product.multiplier", "shop.product.limit", "shop.product.nothing",
                "shop.product.limit-reached", "shop.product.sell",
                "shop.empty.name", "shop.empty.lore",
                "shop.nav.prev.name", "shop.nav.prev.lore", "shop.nav.next.name", "shop.nav.next.lore",
                "shop.nav.prev-categories.name", "shop.nav.next-categories.name",
                "shop.sell-category.name", "shop.sell-category.lore", "shop.sell-all.name", "shop.sell-all.lore",
                "shop.info.name", "shop.info.lore", "shop.info.max-level", "shop.info.no-booster", "shop.info.global-word",
                "shop.editor.name", "shop.editor.lore", "shop.product.demand", "shop.close.name", "shop.back.name",
                "shop.auto.name", "shop.auto.lore-on", "shop.auto.lore-off", "shop.auto.on-word", "shop.auto.off-word",
                "deposit.confirm.name", "deposit.confirm.lore", "hub.locked")) {
            assertTrue(gui.contains(key), "gui.yml lacks " + key);
        }
    }

    @Test
    void configContainsEveryKeyTheCodeUses() throws Exception {
        YamlConfiguration config = load("config.yml");
        for (String key : List.of("features.whole-numbers", "selling.click-amounts.left", "selling.click-amounts.right",
                "selling.click-amounts.shift-left", "selling.click-amounts.shift-right", "selling.default-price",
                "selling.default-currency", "selling.command-cooldown-ms", "default-seller", "demand.enabled",
                "demand.count", "demand.rotate-minutes", "demand.multiplier", "auto-sell.interval-seconds",
                "messages.sold-details", "messages.sold-details-max", "messages.sold-actionbar", "sounds.enabled", "sounds.volume", "sounds.open", "sounds.click",
                "sounds.sell", "sounds.error", "stats.save-interval-seconds", "localization.locale")) {
            assertTrue(config.contains(key), "config.yml lacks " + key);
        }
        ConfigurationSection multipliers = config.getConfigurationSection("multipliers");
        assertNotNull(multipliers);
        for (String id : multipliers.getKeys(false)) {
            assertTrue(multipliers.getDouble(id + ".value") > 1.0);
            assertTrue(!multipliers.getString(id + ".permission", "").isBlank());
        }
    }

    @Test
    void exampleCategoriesAreWellFormed() throws Exception {
        for (String file : List.of("categories/ores.yml", "categories/farm.yml", "categories/mobs.yml")) {
            YamlConfiguration category = load(file);
            assertTrue(category.contains("display-name"), file);
            assertTrue(category.contains("icon.material"), file);
            ConfigurationSection products = category.getConfigurationSection("products");
            assertNotNull(products, file);
            assertTrue(!products.getKeys(false).isEmpty(), file);
            for (String id : products.getKeys(false)) {
                assertTrue(products.contains(id + ".item.material"), file + " " + id);
                assertTrue(products.getDouble(id + ".price") > 0.0, file + " " + id);
            }
        }
    }

    @Test
    void bundledQuestsAreValidAndPointAtBundledProducts() throws Exception {
        YamlConfiguration yaml = load("quests.yml");
        java.util.Map<String, ru.privatenull.pnseller.quest.Quests.Line> lines =
                ru.privatenull.pnseller.quest.Quests.parse(yaml, java.util.logging.Logger.getLogger("test"));
        assertTrue(lines.size() >= 4);
        for (ru.privatenull.pnseller.quest.Quests.Line line : lines.values()) {
            assertTrue(!line.quests().isEmpty(), line.id() + " has no quests");
            for (String required : line.requires()) assertTrue(lines.containsKey(required), line.id() + " requires missing " + required);
            for (ru.privatenull.pnseller.quest.Quests.Quest quest : line.quests()) {
                for (ru.privatenull.pnseller.quest.Quests.Goal goal : quest.goals()) {
                    assertTrue(goal.amount() > 0.0, quest.key());
                    if (goal.product()) {
                        String[] parts = goal.key().split("/");
                        assertTrue(load("categories/" + parts[0] + ".yml").contains("products." + parts[1]),
                                goal.key() + " is not a bundled product");
                    } else if (goal.category()) {
                        assertTrue(getClass().getResource("/categories/" + goal.categoryId() + ".yml") != null, goal.key());
                    }
                }
            }
        }
    }
}
