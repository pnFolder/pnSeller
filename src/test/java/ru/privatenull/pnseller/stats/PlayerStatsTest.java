package ru.privatenull.pnseller.stats;

import org.junit.jupiter.api.Test;
import ru.privatenull.pnseller.model.MatchMode;
import ru.privatenull.pnseller.model.SellerCategory;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerStatsTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 10, 26);

    @Test
    void recordAccumulatesTotalsAndDailyCounters() {
        PlayerStats stats = new PlayerStats();
        stats.record("ores/coal", "vault", 10, 20.0, MONDAY);
        stats.record("ores/coal", "vault", 5, 10.0, MONDAY);
        assertEquals(15, stats.soldItems());
        assertEquals(30.0, stats.earned("vault"), 1e-9);
        assertEquals(15, stats.soldToday("ores/coal", MONDAY));
    }

    @Test
    void dailyCountersResetOnNewDayButTotalsStay() {
        PlayerStats stats = new PlayerStats();
        stats.record("ores/coal", "vault", 10, 20.0, MONDAY);
        assertEquals(0, stats.soldToday("ores/coal", MONDAY.plusDays(1)));
        assertEquals(10, stats.soldItems());
    }

    @Test
    void categoryIdsAreLowercaseSlugs() {
        assertTrue(SellerCategory.isValidId("ores"));
        assertTrue(SellerCategory.isValidId("mob-drops_2"));
        assertFalse(SellerCategory.isValidId("Ores"));
        assertFalse(SellerCategory.isValidId("with space"));
        assertFalse(SellerCategory.isValidId(""));
        assertFalse(SellerCategory.isValidId("a".repeat(33)));
        assertEquals("ores", SellerCategory.normalizeId("  ORES "));
    }

    @Test
    void freeProductIdAvoidsExistingIds() {
        SellerCategory category = new SellerCategory("ores", "Ores", null);
        assertEquals("coal", category.freeProductId("COAL"));
        assertEquals("raw_iron", category.freeProductId("raw iron"));
    }

    @Test
    void matchModeParsingFallsBackToMaterial() {
        assertEquals(MatchMode.EXACT, MatchMode.parse("exact"));
        assertEquals(MatchMode.MATERIAL, MatchMode.parse("nonsense"));
        assertEquals(MatchMode.MATERIAL, MatchMode.parse(null));
        assertEquals(MatchMode.EXACT, MatchMode.MATERIAL.next());
    }
}
