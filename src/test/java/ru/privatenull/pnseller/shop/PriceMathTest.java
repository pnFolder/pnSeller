package ru.privatenull.pnseller.shop;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriceMathTest {

    @Test
    void totalRoundsToCents() {
        assertEquals(3.33, PriceMath.total(1.111, 3, 1.0, false), 1e-9);
        assertEquals(12.5, PriceMath.total(2.5, 5, 1.0, false), 1e-9);
    }

    @Test
    void totalAppliesMultiplier() {
        assertEquals(15.0, PriceMath.total(2.0, 5, 1.5, false), 1e-9);
    }

    @Test
    void wholeCurrencyRoundsDown() {
        assertEquals(7.0, PriceMath.total(1.5, 5, 1.0, true), 1e-9);
        assertEquals(0.0, PriceMath.total(0.1, 3, 1.0, true), 1e-9);
    }

    @Test
    void invalidInputsPayNothing() {
        assertEquals(0.0, PriceMath.total(Double.NaN, 1, 1.0, false));
        assertEquals(0.0, PriceMath.total(-5.0, 1, 1.0, false));
        assertEquals(0.0, PriceMath.total(5.0, 0, 1.0, false));
    }

    @Test
    void bestMultiplierPicksLargestHeldPermission() {
        Map<String, Double> byPermission = new LinkedHashMap<>();
        byPermission.put("vip", 1.25);
        byPermission.put("premium", 1.5);
        assertEquals(1.0, PriceMath.bestMultiplier(byPermission, permission -> false));
        assertEquals(1.25, PriceMath.bestMultiplier(byPermission, Set.of("vip")::contains));
        assertEquals(1.5, PriceMath.bestMultiplier(byPermission, permission -> true));
    }

    @Test
    void multiplierBelowOneIsIgnored() {
        assertEquals(1.0, PriceMath.bestMultiplier(Map.of("penalty", 0.5), permission -> true));
    }

    @Test
    void remainingHonoursDailyLimit() {
        assertEquals(Integer.MAX_VALUE, PriceMath.remaining(-1, 100));
        assertEquals(40, PriceMath.remaining(100, 60));
        assertEquals(0, PriceMath.remaining(100, 120));
    }
}
