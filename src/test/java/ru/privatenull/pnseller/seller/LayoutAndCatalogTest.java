package ru.privatenull.pnseller.seller;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import ru.privatenull.pnseller.catalog.ItemCatalog;
import ru.privatenull.pnseller.progress.Level;
import ru.privatenull.pnseller.support.ServerVersion;
import ru.privatenull.pnseller.support.text.TimeText;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutAndCatalogTest {

    @Test
    void layoutListsSlotsOfARoleInReadingOrder() {
        Layout layout = Layout.parse(List.of("[TTTTTTT]", "PPPPPPPPP", "<ES#I#A>"));
        assertEquals(27, layout.size());
        assertEquals(3, layout.rows());
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), layout.slots(Layout.TAB));
        assertEquals(List.of(0), layout.slots(Layout.TAB_PREV));
        assertEquals(9, layout.slots(Layout.PRODUCT).size());
        assertEquals(List.of(18), layout.slots(Layout.PREV));
        // A short row is padded with empty cells.
        assertEquals(Layout.EMPTY, layout.at(26));
    }

    @Test
    void layoutKeepsAtMostSixRowsAndRejectsEmptyPatterns() {
        Layout tall = Layout.parse(List.of("#", "#", "#", "#", "#", "#", "#", "#"));
        assertEquals(6, tall.rows());
        assertNull(Layout.parse(List.of()));
        assertNull(Layout.parse(null));
    }

    @Test
    void everyDefaultLayoutIsUsable() {
        assertEquals(54, SellerType.SHOP.defaultLayout().size());
        assertEquals(36, SellerType.SHOP.defaultLayout().slots(Layout.PRODUCT).size());
        assertEquals(36, SellerType.DEPOSIT.defaultLayout().slots(Layout.DEPOSIT).size());
        assertTrue(SellerType.DEPOSIT.defaultLayout().has(Layout.CONFIRM));
        assertFalse(SellerType.HUB.defaultLayout().slots(Layout.LINK).isEmpty());
        assertEquals(SellerType.SHOP, SellerType.parse("nonsense"));
        assertEquals(SellerType.DEPOSIT, SellerType.parse("deposit"));
    }

    @Test
    void bundledSellersParseAndKeepTheirRoles() throws Exception {
        for (String name : List.of("main", "deposit", "hub")) {
            YamlConfiguration yaml = load("/sellers/" + name + ".yml");
            Layout layout = Layout.parse(yaml.getStringList("layout.pattern"));
            assertNotNull(layout, name);
            SellerType type = SellerType.parse(yaml.getString("type"));
            switch (type) {
                case SHOP -> assertFalse(layout.slots(Layout.PRODUCT).isEmpty(), name);
                case DEPOSIT -> assertFalse(layout.slots(Layout.DEPOSIT).isEmpty(), name);
                case HUB -> assertFalse(layout.slots(Layout.LINK).isEmpty(), name);
            }
        }
    }

    @Test
    void catalogGatesItemsByServerVersion() throws Exception {
        YamlConfiguration yaml = load("/catalog/materials.yml");
        ItemCatalog old = new ItemCatalog(ServerVersion.parse("1.16.5-R0.1-SNAPSHOT"), name -> true);
        ItemCatalog modern = new ItemCatalog(ServerVersion.parse("1.21.4-R0.1-SNAPSHOT"), name -> true);
        ItemCatalog future = new ItemCatalog(ServerVersion.parse("26.3.build.211-stable"), name -> true);
        for (ItemCatalog catalog : List.of(old, modern, future)) catalog.load(yaml);

        assertTrue(old.available("DIAMOND"));
        assertTrue(old.available("NETHERITE_SCRAP"));
        assertFalse(old.available("RAW_COPPER"));
        assertFalse(old.available("ECHO_SHARD"));
        assertTrue(modern.available("RAW_COPPER"));
        assertTrue(modern.available("PALE_OAK_LOG"));
        assertFalse(modern.available("LEAF_LITTER"));
        assertTrue(future.available("LEAF_LITTER"));
        assertTrue(future.available("DIAMOND"));
    }

    @Test
    void catalogAlsoRequiresTheMaterialToExistOnTheServer() {
        ItemCatalog catalog = new ItemCatalog(ServerVersion.parse("1.21"), Set.of("DIAMOND")::contains);
        assertTrue(catalog.available("diamond"));
        assertFalse(catalog.available("SOMETHING_ELSE"));
        assertFalse(catalog.available(""));
    }

    @Test
    void productVersionRangesAreHonoured() {
        ItemCatalog catalog = new ItemCatalog(ServerVersion.parse("1.20.4"), name -> true);
        assertTrue(catalog.inRange(null, null));
        assertTrue(catalog.inRange("1.17", "1.21"));
        assertFalse(catalog.inRange("1.21", null));
        assertFalse(catalog.inRange("", "1.20"));
        assertTrue(catalog.inRange("garbage", "also garbage"));
    }

    @Test
    void serverVersionOrdersTheNewNumberingAfterTheOld() {
        assertTrue(ServerVersion.parse("26.3").compareTo(ServerVersion.parse("1.21.11")) > 0);
        assertEquals(26, ServerVersion.parse("26.3.build.211-stable").major());
    }

    @Test
    void levelsPickTheHighestReachedThreshold() {
        List<Level> levels = List.of(new Level("A", 0, 1.0), new Level("B", 100, 1.1), new Level("C", 500, 1.3));
        assertEquals("A", Level.of(levels, 99).name());
        assertEquals("B", Level.of(levels, 100).name());
        assertEquals("C", Level.of(levels, 10_000).name());
        assertEquals("B", Level.next(levels, levels.get(0)).name());
        assertNull(Level.next(levels, levels.get(2)));
    }

    @Test
    void timeTextIsShortAndRussian() {
        assertEquals("30 сек", TimeText.format(30_000));
        assertEquals("45 мин", TimeText.format(45 * 60_000L));
        assertEquals("2 ч 5 мин", TimeText.format((2 * 60 + 5) * 60_000L));
        assertEquals("1 ч", TimeText.format(3_600_000L));
    }

    private static YamlConfiguration load(String resource) throws Exception {
        try (InputStream stream = LayoutAndCatalogTest.class.getResourceAsStream(resource)) {
            assertNotNull(stream, resource);
            return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
    }
}
